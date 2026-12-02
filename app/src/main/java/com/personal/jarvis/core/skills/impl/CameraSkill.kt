package com.personal.jarvis.core.skills.impl

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import com.google.gson.JsonObject
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult

class OpenCameraSkill : AssistantSkill {
    override val name = "open_camera"
    override val displayTitle = "Open Camera"
    override val category = "Camera"
    override val description = "Open the phone camera in photo or video mode."
    override val parameters = listOf(
        SkillParam(
            name = "mode",
            description = "Camera mode: 'photo' or 'video'",
            required = false,
            enumValues = listOf("photo", "video")
        )
    )
    override val requiredPermissions = listOf(Manifest.permission.CAMERA)

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val mode = args.get("mode")?.asString?.lowercase() ?: "photo"
        val action = if (mode == "video") {
            MediaStore.INTENT_ACTION_VIDEO_CAMERA
        } else {
            MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        }
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return SkillResult(true, "Opened camera in $mode mode.")
    }
}

class TakePhotoSkill : AssistantSkill {
    override val name = "take_photo"
    override val displayTitle = "Capture Photo"
    override val category = "Camera"
    override val description = "Launch camera capture screen to take a photo right away."
    override val parameters = listOf(
        SkillParam(
            name = "lens",
            description = "Preferred lens: 'back' or 'front' (selfie)",
            required = false,
            enumValues = listOf("back", "front")
        )
    )
    override val requiredPermissions = listOf(Manifest.permission.CAMERA)

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val lens = args.get("lens")?.asString?.lowercase() ?: "back"
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (lens == "front") {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
        }
        context.startActivity(intent)
        return SkillResult(true, "Camera ready with $lens lens.")
    }
}
