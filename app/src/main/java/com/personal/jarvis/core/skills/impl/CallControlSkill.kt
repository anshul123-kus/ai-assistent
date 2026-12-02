package com.personal.jarvis.core.skills.impl

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.telecom.TelecomManager
import com.google.gson.JsonObject
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult

class AnswerCallSkill : AssistantSkill {
    override val name = "answer_call"
    override val displayTitle = "Answer Incoming Call"
    override val category = "Phone"
    override val description = "Accept/pick up the currently ringing incoming phone call."
    override val parameters = emptyList<SkillParam>()
    override val requiredPermissions = listOf(Manifest.permission.ANSWER_PHONE_CALLS)

    @SuppressLint("MissingPermission")
    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        telecom.acceptRingingCall()
        return SkillResult(true, "Incoming call answered.")
    }
}

class RejectCallSkill : AssistantSkill {
    override val name = "reject_call"
    override val displayTitle = "Reject / End Call"
    override val category = "Phone"
    override val description = "Reject a ringing incoming call or end the current active phone call."
    override val parameters = emptyList<SkillParam>()
    override val requiredPermissions = listOf(Manifest.permission.ANSWER_PHONE_CALLS)

    @SuppressLint("MissingPermission")
    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return SkillResult(false, "Rejecting calls programmatically requires Android 9 or higher.")
        }
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        val ended = telecom.endCall()
        return if (ended) {
            SkillResult(true, "Call rejected/ended.")
        } else {
            SkillResult(false, "No active or ringing call to end.")
        }
    }
}

class SpeakerphoneSkill : AssistantSkill {
    override val name = "set_speakerphone"
    override val displayTitle = "Speakerphone Control"
    override val category = "Phone"
    override val description = "Turn speakerphone ON or OFF during a call."
    override val parameters = listOf(
        SkillParam(
            name = "enabled",
            type = "BOOLEAN",
            description = "true to turn speakerphone on, false to turn it off"
        )
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val enabled = args.get("enabled")?.asBoolean ?: true
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = enabled
        return SkillResult(true, if (enabled) "Speakerphone turned ON." else "Speakerphone turned OFF.")
    }
}
