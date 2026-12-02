package com.personal.jarvis.core.skills.impl

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import com.google.gson.JsonObject
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FlashlightSkill : AssistantSkill {
    override val name = "toggle_flashlight"
    override val displayTitle = "Flashlight Control"
    override val category = "System"
    override val description = "Turn the phone's rear flashlight/torch ON or OFF."
    override val parameters = listOf(
        SkillParam("enabled", type = "BOOLEAN", description = "true to turn flashlight ON, false for OFF")
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val enabled = args.get("enabled")?.asBoolean ?: true
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull()
            ?: return SkillResult(false, "No camera flash hardware found on this device.")

        cm.setTorchMode(cameraId, enabled)
        return SkillResult(true, if (enabled) "Flashlight turned ON." else "Flashlight turned OFF.")
    }
}

class OpenAppSkill : AssistantSkill {
    override val name = "open_app"
    override val displayTitle = "Open Installed App"
    override val category = "System"
    override val description = "Open any installed app on the phone by name (e.g., WhatsApp, YouTube, Instagram, Settings, Calculator, Maps)."
    override val parameters = listOf(
        SkillParam("app_name", description = "Name of the app to open")
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val query = args.get("app_name")?.asString?.trim()?.lowercase().orEmpty()
        if (query.isEmpty()) return SkillResult(false, "Provide an app name to open.")

        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(launcherIntent, 0)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().equals(query, ignoreCase = true)
        } ?: apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(query)
        } ?: return SkillResult(false, "Could not find an installed app named '$query'.")

        val pkg = match.activityInfo.packageName
        val launch = pm.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return SkillResult(false, "App '${match.loadLabel(pm)}' cannot be launched.")

        context.startActivity(launch)
        return SkillResult(true, "Opened ${match.loadLabel(pm)}.")
    }
}

class VolumeSkill : AssistantSkill {
    override val name = "set_volume"
    override val displayTitle = "Volume Control"
    override val category = "System"
    override val description = "Adjust phone media or ringtone volume (up, down, mute, max, or specific percentage 0-100)."
    override val parameters = listOf(
        SkillParam(
            name = "action",
            description = "Action: 'up', 'down', 'mute', 'max', or 'set'",
            enumValues = listOf("up", "down", "mute", "max", "set")
        ),
        SkillParam(
            name = "stream",
            description = "Stream type: 'media' or 'ring'",
            required = false,
            enumValues = listOf("media", "ring")
        ),
        SkillParam(
            name = "percent",
            type = "INTEGER",
            description = "Target percentage (0-100) when action is 'set'",
            required = false
        )
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val action = args.get("action")?.asString?.lowercase() ?: "up"
        val streamName = args.get("stream")?.asString?.lowercase() ?: "media"
        val stream = if (streamName == "ring") AudioManager.STREAM_RING else AudioManager.STREAM_MUSIC
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = am.getStreamMaxVolume(stream)
        val curVol = am.getStreamVolume(stream)

        val target = when (action) {
            "up" -> (curVol + (maxVol / 5).coerceAtLeast(1)).coerceAtMost(maxVol)
            "down" -> (curVol - (maxVol / 5).coerceAtLeast(1)).coerceAtLeast(0)
            "mute" -> 0
            "max" -> maxVol
            "set" -> {
                val pct = (args.get("percent")?.asInt ?: 50).coerceIn(0, 100)
                (maxVol * pct) / 100
            }
            else -> curVol
        }
        am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
        val pctNow = if (maxVol > 0) (target * 100) / maxVol else 0
        return SkillResult(true, "$streamName volume set to $pctNow%.")
    }
}

class DeviceStatusSkill : AssistantSkill {
    override val name = "get_device_status"
    override val displayTitle = "Time, Date & Battery Status"
    override val category = "System"
    override val description = "Check current local time, date, day of week, and battery percentage/charging state."
    override val parameters = emptyList<SkillParam>()

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val now = SimpleDateFormat("EEEE, dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val batteryText = if (pct >= 0) "$pct% (${if (charging) "Charging" else "Not charging"})" else "Unknown"
        return SkillResult(true, "Current time: $now. Battery: $batteryText.")
    }
}
