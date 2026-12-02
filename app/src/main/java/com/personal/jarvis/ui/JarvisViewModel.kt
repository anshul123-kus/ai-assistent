package com.personal.jarvis.ui

import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.jarvis.JarvisApp
import com.personal.jarvis.core.ai.LiveSessionState
import com.personal.jarvis.core.ai.TranscriptMessage
import com.personal.jarvis.core.data.MemoryItem
import com.personal.jarvis.core.data.UserConfig
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.service.JarvisForegroundService
import com.personal.jarvis.service.ServiceMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JarvisApp

    val config: StateFlow<UserConfig> = app.configStore.config
    val serviceMode: StateFlow<ServiceMode> = JarvisForegroundService.serviceMode
    val liveState: StateFlow<LiveSessionState> = app.liveClient.state
    val liveError: StateFlow<String?> = app.liveClient.errorMessage
    val transcripts: StateFlow<List<TranscriptMessage>> = app.liveClient.transcripts
    val micAmplitude: StateFlow<Float> = app.audioEngine.micAmplitude

    private val _memories = MutableStateFlow<List<MemoryItem>>(emptyList())
    val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    private val _isSendingText = MutableStateFlow(false)
    val isSendingText: StateFlow<Boolean> = _isSendingText.asStateFlow()

    val skills: List<AssistantSkill> get() = app.skillRegistry.allSkills

    init {
        refreshMemories()
    }

    fun updateConfig(transform: (UserConfig) -> UserConfig) {
        app.configStore.update(transform)
    }

    fun toggleLiveMode() {
        JarvisForegroundService.toggleLiveMode(app)
    }

    fun startStandbyService() {
        JarvisForegroundService.startStandby(app)
    }

    fun stopBackgroundService() {
        JarvisForegroundService.stopService(app)
    }

    fun sendTextCommand(text: String, speakReply: Boolean = true) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        // If Live Mode is active, forward directly into the live session
        if (serviceMode.value == ServiceMode.LIVE_ACTIVE &&
            (liveState.value == LiveSessionState.LISTENING || liveState.value == LiveSessionState.SPEAKING)
        ) {
            app.liveClient.sendTextPrompt(trimmed)
            return
        }

        // Otherwise run via standard REST Gemini client + TTS
        viewModelScope.launch {
            _isSendingText.value = true
            app.liveClient.appendLocalLog(trimmed, isUser = true)
            val reply = app.restClient.sendMessage(trimmed, config.value)
            if (reply.executedTools.isNotEmpty()) {
                app.liveClient.appendLocalLog(
                    "Skills run: ${reply.executedTools.joinToString(", ")}",
                    isToolEvent = true
                )
            }
            app.liveClient.appendLocalLog(reply.text, isUser = false)
            if (speakReply) {
                app.ttsHelper.speak(reply.text)
            }
            refreshMemories()
            _isSendingText.value = false
        }
    }

    fun refreshMemories() {
        _memories.value = app.memoryDb.getAllMemories(100)
    }

    fun addManualMemory(category: String, content: String, alias: String?) {
        if (content.isBlank()) return
        app.memoryDb.addMemory(category, content, alias?.takeIf { it.isNotBlank() })
        refreshMemories()
    }

    fun deleteMemory(id: Long) {
        app.memoryDb.deleteMemoryById(id)
        refreshMemories()
    }

    fun isPermissionGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(app, permission) == PackageManager.PERMISSION_GRANTED
    }
}
