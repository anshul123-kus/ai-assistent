package com.personal.jarvis.core.skills.impl

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.google.gson.JsonObject
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult

class SetAlarmSkill : AssistantSkill {
    override val name = "set_alarm"
    override val displayTitle = "Set Alarm"
    override val category = "Time"
    override val description = "Set an alarm for a specific hour (24h format) and minute."
    override val parameters = listOf(
        SkillParam("hour", type = "INTEGER", description = "Hour in 24-hour format (0-23)"),
        SkillParam("minute", type = "INTEGER", description = "Minute (0-59)"),
        SkillParam("label", description = "Optional alarm label", required = false)
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val hour = (args.get("hour")?.asInt ?: return SkillResult(false, "Hour is required")).coerceIn(0, 23)
        val minute = (args.get("minute")?.asInt ?: 0).coerceIn(0, 59)
        val label = args.get("label")?.asString ?: "Jarvis Alarm"

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return SkillResult(true, String.format("Alarm set for %02d:%02d (%s).", hour, minute, label))
    }
}

class SetTimerSkill : AssistantSkill {
    override val name = "set_timer"
    override val displayTitle = "Set Countdown Timer"
    override val category = "Time"
    override val description = "Start a countdown timer for a given number of seconds."
    override val parameters = listOf(
        SkillParam("seconds", type = "INTEGER", description = "Duration in seconds"),
        SkillParam("label", description = "Optional timer label", required = false)
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val seconds = (args.get("seconds")?.asInt ?: return SkillResult(false, "Seconds is required")).coerceAtLeast(1)
        val label = args.get("label")?.asString ?: "Jarvis Timer"

        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return SkillResult(true, "Timer started for $seconds seconds ($label).")
    }
}
