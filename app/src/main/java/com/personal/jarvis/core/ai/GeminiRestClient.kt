package com.personal.jarvis.core.ai

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.data.UserConfig
import com.personal.jarvis.core.skills.SkillRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class RestChatReply(
    val text: String,
    val executedTools: List<String>
)

/**
 * Standard REST generateContent client (gemini-3.8-flash) with automatic multi-turn
 * function calling loop for text chat and fallback voice commands.
 */
class GeminiRestClient(
    private val context: Context,
    private val skillRegistry: SkillRegistry,
    private val memoryDb: MemoryDatabase
) {
    private val gson = Gson()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val conversationHistory = mutableListOf<JsonObject>()

    fun clearHistory() {
        conversationHistory.clear()
    }

    suspend fun sendMessage(userText: String, config: UserConfig): RestChatReply = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext RestChatReply(
                text = "Gemini API key missing hai. Settings mein jaakar apni API key save karein.",
                executedTools = emptyList()
            )
        }

        val userMsg = JsonObject().apply {
            addProperty("role", "user")
            add("parts", JsonArray().apply {
                add(JsonObject().apply { addProperty("text", userText) })
            })
        }
        conversationHistory.add(userMsg)
        trimHistory()

        val toolsRun = mutableListOf<String>()
        val systemPrompt = SystemPromptBuilder.build(config, memoryDb)

        repeat(5) {
            val body = JsonObject().apply {
                add("systemInstruction", JsonObject().apply {
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", systemPrompt) })
                    })
                })
                add("contents", JsonArray().apply {
                    conversationHistory.forEach { add(it) }
                })
                add("tools", skillRegistry.toGeminiToolsArray())
            }

            val url =
                "https://generativelanguage.googleapis.com/v1beta/models/${config.chatModel}:generateContent?key=${config.apiKey}"
            val req = Request.Builder()
                .url(url)
                .post(gson.toJson(body).toRequestBody("application/json".toMediaType()))
                .build()

            val responseJson = httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext RestChatReply(
                        text = "API error (${resp.code}): ${raw.take(180)}",
                        executedTools = toolsRun
                    )
                }
                JsonParser.parseString(raw).asJsonObject
            }

            val candidate = responseJson.getAsJsonArray("candidates")
                ?.firstOrNull()?.asJsonObject
                ?: return@withContext RestChatReply("Koi response nahi mila.", toolsRun)

            val content = candidate.getAsJsonObject("content")
                ?: return@withContext RestChatReply("Empty response.", toolsRun)

            conversationHistory.add(content)
            val parts = content.getAsJsonArray("parts") ?: JsonArray()

            val functionCalls = parts.mapNotNull { el ->
                val obj = el.asJsonObject
                if (obj.has("functionCall")) obj.getAsJsonObject("functionCall") else null
            }

            if (functionCalls.isEmpty()) {
                val replyText = parts.mapNotNull { it.asJsonObject.get("text")?.asString }
                    .joinToString("\n")
                    .trim()
                    .ifEmpty { "Done." }
                return@withContext RestChatReply(
                    text = SystemPromptBuilder.sanitizeCreatorClaim(replyText, config),
                    executedTools = toolsRun
                )
            }

            // Execute requested skills and send functionResponse back to model
            val responseParts = JsonArray()
            for (fc in functionCalls) {
                val name = fc.get("name")?.asString ?: continue
                val args = fc.getAsJsonObject("args") ?: JsonObject()
                toolsRun.add(name)
                val result = skillRegistry.dispatch(name, args, context)
                responseParts.add(JsonObject().apply {
                    add("functionResponse", JsonObject().apply {
                        addProperty("name", name)
                        add("response", JsonObject().apply {
                            addProperty("success", result.success)
                            addProperty("result", result.message)
                        })
                    })
                })
            }

            conversationHistory.add(JsonObject().apply {
                addProperty("role", "user")
                add("parts", responseParts)
            })
        }

        RestChatReply("Task complete hua.", toolsRun)
    }

    private fun trimHistory() {
        while (conversationHistory.size > 24) {
            conversationHistory.removeAt(0)
        }
    }
}
