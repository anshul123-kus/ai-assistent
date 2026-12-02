package com.personal.jarvis.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.personal.jarvis.JarvisApp
import com.personal.jarvis.MainActivity
import com.personal.jarvis.R
import com.personal.jarvis.core.ai.LiveSessionState
import com.personal.jarvis.core.voice.WakeWordEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

enum class ServiceMode {
    STOPPED,
    STANDBY_WAKE_WORD,
    LIVE_ACTIVE
}

/**
 * Persistent Foreground Microphone Service that keeps Jarvis alive in the background
 * (and even with screen off when WakeLock is enabled):
 * - STANDBY_WAKE_WORD: passively waits for "Hey Jarvis"
 * - LIVE_ACTIVE: continuous Gemini Live API voice conversation + tool execution
 */
class JarvisForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeWordEngine: WakeWordEngine? = null
    private var floatingOrb: FloatingOrbOverlay? = null

    private val app get() = JarvisApp.instance

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        floatingOrb = FloatingOrbOverlay(this) {
            toggleLiveMode(this)
        }

        wakeWordEngine = WakeWordEngine(this) {
            // Wake word detected in background -> automatically enter Gemini Live Mode!
            Handler(Looper.getMainLooper()).post {
                enterLiveMode(initialPrompt = null)
            }
        }

        serviceScope.launch {
            combine(
                _serviceMode,
                app.liveClient.state,
                app.audioEngine.micAmplitude
            ) { mode, liveState, amp ->
                Triple(mode, liveState, amp)
            }.collect { (mode, liveState, amp) ->
                floatingOrb?.updateVisual(mode, liveState, amp)
                updateNotification(mode, liveState)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()

        when (intent?.action) {
            ACTION_START_STANDBY -> enterStandbyMode()
            ACTION_START_LIVE -> {
                val prompt = intent.getStringExtra(EXTRA_INITIAL_PROMPT)
                enterLiveMode(prompt)
            }
            ACTION_STOP_LIVE_TO_STANDBY -> {
                if (app.configStore.current.wakeWordEnabled) {
                    enterStandbyMode()
                } else {
                    stopAll()
                }
            }
            ACTION_TOGGLE_LIVE -> {
                if (_serviceMode.value == ServiceMode.LIVE_ACTIVE) {
                    if (app.configStore.current.wakeWordEnabled) enterStandbyMode() else stopAll()
                } else {
                    enterLiveMode(null)
                }
            }
            ACTION_INCOMING_CALL -> {
                val caller = intent.getStringExtra(EXTRA_CALLER_NAME) ?: "Unknown caller"
                handleIncomingCallAnnouncement(caller)
            }
            ACTION_STOP_SERVICE -> stopAll()
            else -> {
                if (_serviceMode.value == ServiceMode.STOPPED) {
                    enterStandbyMode()
                }
            }
        }
        return START_STICKY
    }

    private fun enterStandbyMode() {
        if (!hasMicPermission()) {
            stopAll()
            return
        }
        app.liveClient.disconnect()
        _serviceMode.value = ServiceMode.STANDBY_WAKE_WORD
        acquireWakeLockIfNeeded()
        updateOrbVisibility()
        val wakeWord = app.configStore.current.wakeWord
        wakeWordEngine?.start(serviceScope, wakeWord)
    }

    private fun enterLiveMode(initialPrompt: String?) {
        if (!hasMicPermission()) return
        wakeWordEngine?.stop()
        _serviceMode.value = ServiceMode.LIVE_ACTIVE
        acquireWakeLockIfNeeded()
        updateOrbVisibility()
        app.liveClient.connect(app.configStore.current, serviceScope, initialPrompt)
    }

    private fun handleIncomingCallAnnouncement(caller: String) {
        val config = app.configStore.current
        if (!hasMicPermission()) return

        if (_serviceMode.value == ServiceMode.LIVE_ACTIVE) {
            app.liveClient.sendTextPrompt(
                "Incoming phone call from $caller right now! Tell ${config.creatorName} who is calling and ask if they want to answer_call or reject_call."
            )
            return
        }

        // Speak caller name aloud via TTS, then briefly enter Live Mode so user can say "Haan uthao" or "Kat do"
        app.liveClient.appendLocalLog("Incoming call: $caller", isToolEvent = true)
        app.ttsHelper.speak("$caller ka call aa raha hai. Uthaun kya?") {
            Handler(Looper.getMainLooper()).post {
                if (config.apiKey.isNotBlank()) {
                    enterLiveMode(
                        initialPrompt = "An incoming call from $caller is ringing right now. Listen for ${config.creatorName}'s command: if they say yes/pick up/uthao, call answer_call; if they say no/reject/kaat do, call reject_call."
                    )
                }
            }
        }
    }

    private fun stopAll() {
        wakeWordEngine?.stop()
        app.liveClient.disconnect()
        floatingOrb?.hide()
        releaseWakeLock()
        _serviceMode.value = ServiceMode.STOPPED
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateOrbVisibility() {
        val showOrb = app.configStore.current.floatingOrbEnabled && _serviceMode.value != ServiceMode.STOPPED
        if (showOrb) {
            floatingOrb?.show()
        } else {
            floatingOrb?.hide()
        }
    }

    private fun ensureForeground() {
        val notification = buildNotification(_serviceMode.value, app.liveClient.state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(mode: ServiceMode, liveState: LiveSessionState) {
        if (mode == ServiceMode.STOPPED) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(mode, liveState))
    }

    private fun buildNotification(mode: ServiceMode, liveState: LiveSessionState): Notification {
        val config = app.configStore.current
        val openAppIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisForegroundService::class.java).setAction(ACTION_TOGGLE_LIVE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, JarvisForegroundService::class.java).setAction(ACTION_STOP_SERVICE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLine = when (mode) {
            ServiceMode.LIVE_ACTIVE -> when (liveState) {
                LiveSessionState.CONNECTING -> "Connecting Gemini Live..."
                LiveSessionState.LISTENING -> "Live Mode ON • Listening in background"
                LiveSessionState.SPEAKING -> "Live Mode ON • Speaking..."
                LiveSessionState.EXECUTING_SKILL -> "Live Mode ON • Running task..."
                LiveSessionState.ERROR -> "Live Error • Tap to retry"
                LiveSessionState.DISCONNECTED -> "Live paused"
            }
            ServiceMode.STANDBY_WAKE_WORD -> "Standby • Say \"${config.wakeWord}\" anytime"
            ServiceMode.STOPPED -> "Stopped"
        }

        val toggleLabel = if (mode == ServiceMode.LIVE_ACTIVE) "Pause Live" else "Start Live"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("${config.assistantName} (${config.creatorName}'s AI)")
            .setContentText(statusLine)
            .setSmallIcon(R.drawable.ic_jarvis_mic)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Jarvis Background Voice Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps wake-word and Live Mode active even when screen is minimized or off."
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLockIfNeeded() {
        if (!app.configStore.current.keepScreenOffWakeLock) {
            releaseWakeLock()
            return
        }
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Jarvis::VoiceWakeLock").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L) // Up to 6h continuous safety cap
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        wakeWordEngine?.stop()
        floatingOrb?.hide()
        releaseWakeLock()
        _serviceMode.value = ServiceMode.STOPPED
        serviceScope.cancel()
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_voice_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START_STANDBY = "com.personal.jarvis.START_STANDBY"
        const val ACTION_START_LIVE = "com.personal.jarvis.START_LIVE"
        const val ACTION_STOP_LIVE_TO_STANDBY = "com.personal.jarvis.STOP_LIVE_TO_STANDBY"
        const val ACTION_TOGGLE_LIVE = "com.personal.jarvis.TOGGLE_LIVE"
        const val ACTION_STOP_SERVICE = "com.personal.jarvis.STOP_SERVICE"
        const val ACTION_INCOMING_CALL = "com.personal.jarvis.INCOMING_CALL"

        const val EXTRA_INITIAL_PROMPT = "extra_initial_prompt"
        const val EXTRA_CALLER_NAME = "extra_caller_name"

        private val _serviceMode = MutableStateFlow(ServiceMode.STOPPED)
        val serviceMode: StateFlow<ServiceMode> = _serviceMode.asStateFlow()

        fun startStandby(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).setAction(ACTION_START_STANDBY)
            ContextCompat.startForegroundService(context, intent)
        }

        fun startLive(context: Context, initialPrompt: String? = null) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_START_LIVE
                if (!initialPrompt.isNullOrBlank()) {
                    putExtra(EXTRA_INITIAL_PROMPT, initialPrompt)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun toggleLiveMode(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).setAction(ACTION_TOGGLE_LIVE)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).setAction(ACTION_STOP_SERVICE)
            context.startService(intent)
        }

        fun notifyIncomingCall(context: Context, callerName: String) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_INCOMING_CALL
                putExtra(EXTRA_CALLER_NAME, callerName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun requestStopLiveSoon(context: Context) {
            CoroutineScope(Dispatchers.Main).launch {
                delay(1800)
                val intent = Intent(context, JarvisForegroundService::class.java)
                    .setAction(ACTION_STOP_LIVE_TO_STANDBY)
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
