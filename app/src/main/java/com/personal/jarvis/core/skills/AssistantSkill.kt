package com.personal.jarvis.core.skills

import android.content.Context
import com.google.gson.JsonObject

data class SkillParam(
    val name: String,
    val type: String = "STRING",
    val description: String,
    val required: Boolean = true,
    val enumValues: List<String>? = null
)

data class SkillResult(
    val success: Boolean,
    val message: String,
    val data: Map<String, Any?> = emptyMap()
)

/**
 * Plug-and-play interface for all Jarvis capabilities.
 * To add a new feature (e.g. Camera, Smart Home, Notes), implement this interface
 * and add one line to SkillCatalog.allSkills() without modifying core voice or AI code.
 */
interface AssistantSkill {
    val name: String
    val displayTitle: String
    val category: String
    val description: String
    val parameters: List<SkillParam>
    val requiredPermissions: List<String> get() = emptyList()

    suspend fun execute(args: JsonObject, context: Context): SkillResult
}
