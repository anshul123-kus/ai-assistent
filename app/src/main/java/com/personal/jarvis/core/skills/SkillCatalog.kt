package com.personal.jarvis.core.skills

import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.skills.impl.AnswerCallSkill
import com.personal.jarvis.core.skills.impl.CallSkill
import com.personal.jarvis.core.skills.impl.DeleteMemorySkill
import com.personal.jarvis.core.skills.impl.DeviceStatusSkill
import com.personal.jarvis.core.skills.impl.FlashlightSkill
import com.personal.jarvis.core.skills.impl.GoogleSearchSkill
import com.personal.jarvis.core.skills.impl.NavigateSkill
import com.personal.jarvis.core.skills.impl.OpenAppSkill
import com.personal.jarvis.core.skills.impl.OpenCameraSkill
import com.personal.jarvis.core.skills.impl.PlayYouTubeSkill
import com.personal.jarvis.core.skills.impl.RecallMemorySkill
import com.personal.jarvis.core.skills.impl.RejectCallSkill
import com.personal.jarvis.core.skills.impl.SaveMemorySkill
import com.personal.jarvis.core.skills.impl.SendSmsSkill
import com.personal.jarvis.core.skills.impl.SendWhatsAppSkill
import com.personal.jarvis.core.skills.impl.SetAlarmSkill
import com.personal.jarvis.core.skills.impl.SetTimerSkill
import com.personal.jarvis.core.skills.impl.SpeakerphoneSkill
import com.personal.jarvis.core.skills.impl.StopLiveModeSkill
import com.personal.jarvis.core.skills.impl.TakePhotoSkill
import com.personal.jarvis.core.skills.impl.TakeScreenshotSkill
import com.personal.jarvis.core.skills.impl.VolumeSkill

/**
 * Single registration file for all plug-and-play AssistantSkills.
 * Add any new Skill class here — zero changes needed anywhere else in the app!
 */
object SkillCatalog {
    fun buildRegistry(memoryDb: MemoryDatabase): SkillRegistry {
        val skills: List<AssistantSkill> = listOf(
            // Phone & Calls
            CallSkill(memoryDb),
            AnswerCallSkill(),
            RejectCallSkill(),
            SpeakerphoneSkill(),

            // Messaging
            SendSmsSkill(memoryDb),
            SendWhatsAppSkill(memoryDb),

            // Camera
            OpenCameraSkill(),
            TakePhotoSkill(),

            // Personal Memory
            SaveMemorySkill(memoryDb),
            RecallMemorySkill(memoryDb),
            DeleteMemorySkill(memoryDb),

            // Device & System
            FlashlightSkill(),
            OpenAppSkill(),
            VolumeSkill(),
            DeviceStatusSkill(),
            TakeScreenshotSkill(),
            StopLiveModeSkill(),

            // Alarms, Media & Navigation
            SetAlarmSkill(),
            SetTimerSkill(),
            PlayYouTubeSkill(),
            GoogleSearchSkill(),
            NavigateSkill()
        )
        return SkillRegistry(skills)
    }
}
