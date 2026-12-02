package com.personal.jarvis.core.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Passive background wake-word detector.
 * Uses a low-CPU AudioRecord RMS voice gate first (silent — no constant beeps) and
 * invokes Android SpeechRecognizer only when voice activity is detected, checking for
 * the user's configured wake word (e.g. "hey jarvis", "jarvis").
 */
class WakeWordEngine(
    private val context: Context,
    private val onWakeWordDetected: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var monitorJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    @Volatile
    private var running = false
    @Volatile
    private var recognizing = false
    @Volatile
    private var wakePhrase: String = "hey jarvis"

    fun start(scope: CoroutineScope, wakeWord: String) {
        stop()
        wakePhrase = wakeWord.trim().lowercase().ifEmpty { "hey jarvis" }
        running = true

        monitorJob = scope.launch(Dispatchers.IO) {
            while (isActive && running) {
                if (recognizing) {
                    delay(200)
                    continue
                }
                val speechDetected = waitForVoiceActivity()
                if (!running || !isActive) break
                if (speechDetected) {
                    recognizing = true
                    mainHandler.post { startSingleRecognition() }
                    // Wait until recognition finishes (max ~6s)
                    var waited = 0
                    while (recognizing && running && isActive && waited < 6000) {
                        delay(150)
                        waited += 150
                    }
                    delay(350)
                }
            }
        }
    }

    fun stop() {
        running = false
        recognizing = false
        monitorJob?.cancel()
        monitorJob = null
        mainHandler.post { destroyRecognizer() }
    }

    @SuppressLint("MissingPermission")
    private fun waitForVoiceActivity(): Boolean {
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
        } catch (_: Exception) {
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }

        return try {
            record.startRecording()
            val buf = ByteArray(1600) // ~50ms
            var consecutiveLoudFrames = 0
            while (running && !recognizing) {
                val read = record.read(buf, 0, buf.size)
                if (read > 1) {
                    val rms = computeRms(buf, read)
                    if (rms > 850.0) {
                        consecutiveLoudFrames++
                        if (consecutiveLoudFrames >= 2) {
                            return true
                        }
                    } else {
                        consecutiveLoudFrames = 0
                    }
                }
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            try {
                record.stop()
            } catch (_: Exception) {
            }
            record.release()
        }
    }

    private fun startSingleRecognition() {
        if (!running) {
            recognizing = false
            return
        }
        destroyRecognizer()

        val recognizer = createBestRecognizer()
        if (recognizer == null) {
            recognizing = false
            return
        }
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                destroyRecognizer()
                recognizing = false
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (matchesWakeWord(matches)) {
                    triggerWake()
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (matchesWakeWord(matches)) {
                    triggerWake()
                } else {
                    destroyRecognizer()
                    recognizing = false
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            destroyRecognizer()
            recognizing = false
        }
    }

    private fun createBestRecognizer(): SpeechRecognizer? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }
        } catch (_: Exception) {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }
        }
    }

    private fun matchesWakeWord(candidates: List<String>?): Boolean {
        if (candidates.isNullOrEmpty()) return false
        val coreToken = wakePhrase.removePrefix("hey ").removePrefix("ok ").removePrefix("hi ").trim()
        val variants = buildSet {
            add(wakePhrase)
            if (coreToken.isNotEmpty()) {
                add(coreToken)
                add("hey $coreToken")
                add("ok $coreToken")
                add("hi $coreToken")
            }
            if (coreToken == "jarvis") {
                add("jarves")
                add("hey jarves")
                add("service")
                add("hey service")
            }
        }
        return candidates.any { spoken ->
            val lower = spoken.lowercase().trim()
            variants.any { v -> lower.contains(v) }
        }
    }

    private fun triggerWake() {
        stop()
        onWakeWordDetected()
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun computeRms(bytes: ByteArray, length: Int): Double {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val s = ((bytes[i].toInt() and 0xFF) or (bytes[i + 1].toInt() shl 8)).toShort().toDouble()
            sum += s * s
            count++
            i += 2
        }
        return if (count > 0) sqrt(sum / count) else 0.0
    }
}
