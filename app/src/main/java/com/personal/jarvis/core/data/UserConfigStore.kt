package com.personal.jarvis.core.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserConfig(
    val creatorName: String = "Boss",
    val assistantName: String = "Jarvis",
    val wakeWord: String = "hey jarvis",
    val apiKey: String = "",
    val liveModel: String = "gemini-3.8-live",
    val chatModel: String = "gemini-3.8-flash",
    val liveVoiceName: String = "Puck",
    val preferredLanguage: String = "Hinglish",
    val wakeWordEnabled: Boolean = true,
    val keepScreenOffWakeLock: Boolean = true,
    val floatingOrbEnabled: Boolean = true,
    val announceIncomingCalls: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val onboardingDone: Boolean = false
)

/**
 * Persists user identity, assistant personalization, and runtime preferences locally.
 * API key never leaves the device except in direct calls to Gemini endpoints.
 */
class UserConfigStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("jarvis_user_config", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadFromPrefs())
    val config: StateFlow<UserConfig> = _config.asStateFlow()

    val current: UserConfig get() = _config.value

    private fun loadFromPrefs(): UserConfig {
        return UserConfig(
            creatorName = prefs.getString("creator_name", "Boss") ?: "Boss",
            assistantName = prefs.getString("assistant_name", "Jarvis") ?: "Jarvis",
            wakeWord = prefs.getString("wake_word", "hey jarvis") ?: "hey jarvis",
            apiKey = prefs.getString("api_key", "") ?: "",
            liveModel = prefs.getString("live_model", "gemini-3.8-live") ?: "gemini-3.8-live",
            chatModel = prefs.getString("chat_model", "gemini-3.8-flash") ?: "gemini-3.8-flash",
            liveVoiceName = prefs.getString("live_voice_name", "Puck") ?: "Puck",
            preferredLanguage = prefs.getString("preferred_language", "Hinglish") ?: "Hinglish",
            wakeWordEnabled = prefs.getBoolean("wake_word_enabled", true),
            keepScreenOffWakeLock = prefs.getBoolean("keep_screen_off_wakelock", true),
            floatingOrbEnabled = prefs.getBoolean("floating_orb_enabled", true),
            announceIncomingCalls = prefs.getBoolean("announce_incoming_calls", true),
            autoStartOnBoot = prefs.getBoolean("auto_start_on_boot", true),
            onboardingDone = prefs.getBoolean("onboarding_done", false)
        )
    }

    fun update(transform: (UserConfig) -> UserConfig) {
        val updated = transform(_config.value)
        prefs.edit().apply {
            putString("creator_name", updated.creatorName.trim().ifEmpty { "Boss" })
            putString("assistant_name", updated.assistantName.trim().ifEmpty { "Jarvis" })
            putString("wake_word", updated.wakeWord.trim().lowercase().ifEmpty { "hey jarvis" })
            putString("api_key", updated.apiKey.trim())
            putString("live_model", updated.liveModel.trim().ifEmpty { "gemini-3.8-live" })
            putString("chat_model", updated.chatModel.trim().ifEmpty { "gemini-3.8-flash" })
            putString("live_voice_name", updated.liveVoiceName.trim().ifEmpty { "Puck" })
            putString("preferred_language", updated.preferredLanguage)
            putBoolean("wake_word_enabled", updated.wakeWordEnabled)
            putBoolean("keep_screen_off_wakelock", updated.keepScreenOffWakeLock)
            putBoolean("floating_orb_enabled", updated.floatingOrbEnabled)
            putBoolean("announce_incoming_calls", updated.announceIncomingCalls)
            putBoolean("auto_start_on_boot", updated.autoStartOnBoot)
            putBoolean("onboarding_done", updated.onboardingDone)
        }.apply()
        _config.value = loadFromPrefs()
    }
}
