package com.personal.jarvis.core.skills.impl

import android.content.Context
import com.google.gson.JsonObject
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult
import com.personal.jarvis.service.JarvisAccessibilityService
import com.personal.jarvis.service.JarvisForegroundService

class StopLiveModeSkill : AssistantSkill {
    override val name = "stop_live_mode"
    override val displayTitle = "Pause / Sleep Live Mode"
    override val category = "System"
    override val description = "Stop continuous Live Mode conversation and return Jarvis to passive wake-word standby when the user says goodbye, sleep, or stop listening."
    override val parameters = emptyList<SkillParam>()

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        JarvisForegroundService.requestStopLiveSoon(context)
        return SkillResult(true, "Stopping Live Mode and entering standby wake-word mode.")
    }
}

class TakeScreenshotSkill : AssistantSkill {
    override val name = "take_screenshot"
    override val displayTitle = "Take Screenshot"
    override val category = "System"
    override val description = "Take a screenshot of the current phone screen (requires Jarvis Accessibility Helper enabled)."
    override val parameters = emptyList<SkillParam>()

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val ok = JarvisAccessibilityService.requestScreenshot()
        return if (ok) {
            SkillResult(true, "Screenshot captured.")
        } else {
            SkillResult(false, "Enable Jarvis Accessibility Helper in Settings to capture screenshots by voice.")
        }
    }
}
