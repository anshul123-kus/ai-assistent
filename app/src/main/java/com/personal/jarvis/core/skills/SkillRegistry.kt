package com.personal.jarvis.core.skills

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Central plugin registry that exposes all registered AssistantSkills as Gemini
 * functionDeclarations and routes AI tool calls safely with automatic permission checks.
 */
class SkillRegistry(skills: List<AssistantSkill>) {

    private val skillMap: Map<String, AssistantSkill> = skills.associateBy { it.name }
    val allSkills: List<AssistantSkill> = skills

    fun toGeminiFunctionDeclarations(): JsonArray {
        val declarations = JsonArray()
        for (skill in allSkills) {
            val fn = JsonObject().apply {
                addProperty("name", skill.name)
                addProperty("description", skill.description)
                val paramsObj = JsonObject().apply {
                    addProperty("type", "OBJECT")
                    val props = JsonObject()
                    val req = JsonArray()
                    for (param in skill.parameters) {
                        val prop = JsonObject().apply {
                            addProperty("type", param.type)
                            addProperty("description", param.description)
                            if (!param.enumValues.isNullOrEmpty()) {
                                val enums = JsonArray()
                                param.enumValues.forEach { enums.add(it) }
                                add("enum", enums)
                            }
                        }
                        props.add(param.name, prop)
                        if (param.required) {
                            req.add(param.name)
                        }
                    }
                    add("properties", props)
                    if (req.size() > 0) {
                        add("required", req)
                    }
                }
                add("parameters", paramsObj)
            }
            declarations.add(fn)
        }
        return declarations
    }

    fun toGeminiToolsArray(): JsonArray {
        val wrapper = JsonObject().apply {
            add("functionDeclarations", toGeminiFunctionDeclarations())
        }
        return JsonArray().apply { add(wrapper) }
    }

    suspend fun dispatch(name: String, args: JsonObject, context: Context): SkillResult {
        val skill = skillMap[name]
            ?: return SkillResult(false, "Unknown skill '$name'. Inform the user this feature is not installed.")

        val missingPermissions = skill.requiredPermissions.filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            val shortNames = missingPermissions.joinToString(", ") { it.substringAfterLast('.') }
            return SkillResult(
                success = false,
                message = "Missing Android permission(s): $shortNames. Ask the user to grant it in Jarvis Settings."
            )
        }

        return try {
            skill.execute(args, context)
        } catch (t: Throwable) {
            SkillResult(false, "Failed to run ${skill.displayTitle}: ${t.message ?: "unknown error"}")
        }
    }
}
