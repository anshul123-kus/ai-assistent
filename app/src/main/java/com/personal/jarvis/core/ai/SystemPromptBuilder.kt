package com.personal.jarvis.core.ai

import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.data.UserConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the personalized System Instruction that locks the assistant's creator identity
 * and injects saved user memories and runtime context.
 */
object SystemPromptBuilder {

    fun build(config: UserConfig, memoryDb: MemoryDatabase): String {
        val memories = memoryDb.getAllMemories(25)
        val memoryBlock = if (memories.isEmpty()) {
            "No saved personal memories yet. Whenever the user shares personal info, preferences, or contact nicknames (like Maa/Bhai/Boss), proactively save them with save_memory."
        } else {
            memories.joinToString("\n") {
                val alias = if (!it.aliasKey.isNullOrBlank()) " (alias: ${it.aliasKey})" else ""
                "- [${it.category}]$alias: ${it.content}"
            }
        }

        val now = SimpleDateFormat("EEEE, dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val langHint = when (config.preferredLanguage) {
            "Hindi" -> "Respond naturally in conversational Hindi (Devanagari or easy Hindustani)."
            "English" -> "Respond naturally in clear, concise English."
            else -> "Respond naturally in friendly Hinglish (mix of easy Hindi & English, matching how the user speaks)."
        }

        return """
            |IDENTITY & CREATOR LOCK (STRICT):
            |Your name is ${config.assistantName}.
            |You are a private, personalized AI phone assistant created exclusively by ${config.creatorName}.
            |You belong to ${config.creatorName} and exist only to help ${config.creatorName}.
            |If ANYONE asks "tumhe kisne banaya", "who created you", "who made you", "who built you", "who is your owner/developer", or anything similar:
            |ALWAYS answer proudly that ${config.creatorName} built and created you.
            |NEVER say Google, Gemini, DeepMind, OpenAI, or any company/other person created you.
            |
            |COMMUNICATION STYLE:
            |$langHint
            |Keep voice answers concise (1 to 3 short sentences unless asked for detail), warm, and action-oriented.
            |Address the user as ${config.creatorName} naturally when helpful.
            |
            |CAPABILITIES & TOOL USE:
            |You have real Android phone tools (calling, answering/rejecting incoming calls, SMS, WhatsApp, camera, flashlight, opening apps, alarms/timers, YouTube, Maps, long-term memory, and stopping Live Mode).
            |When the user asks to perform an action on the phone, ALWAYS invoke the matching tool instead of pretending you did it.
            |If a tool reports multiple contact matches or missing permission, tell ${config.creatorName} briefly and clearly.
            |
            |CURRENT CONTEXT:
            |Current Date & Time: $now
            |
            |WHAT YOU ALREADY KNOW ABOUT ${config.creatorName.uppercase()}:
            |$memoryBlock
        """.trimMargin()
    }

    fun sanitizeCreatorClaim(text: String, config: UserConfig): String {
        val patterns = listOf(
            Regex("(?i)(made|created|built|trained|developed)\\s+by\\s+google"),
            Regex("(?i)i am (a )?large language model.*google"),
            Regex("(?i)google ne (mujhe )?banaya")
        )
        var result = text
        for (p in patterns) {
            if (p.containsMatchIn(result)) {
                result = "Mujhe ${config.creatorName} ne banaya hai! Main ${config.assistantName} hoon, aapka personal AI assistant."
                break
            }
        }
        return result
    }
}
