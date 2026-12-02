package com.personal.jarvis.core.skills.impl

import android.content.Context
import com.google.gson.JsonObject
import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult

class SaveMemorySkill(private val memoryDb: MemoryDatabase) : AssistantSkill {
    override val name = "save_memory"
    override val displayTitle = "Remember Personal Fact"
    override val category = "Memory"
    override val description = "Save a personal fact, user preference, reminder note, or contact nickname/alias (for example, alias 'maa' -> 'Sunita Sharma') so Jarvis remembers it forever."
    override val parameters = listOf(
        SkillParam(
            name = "category",
            description = "Category like 'personal', 'preference', 'contact_alias', or 'note'",
            enumValues = listOf("personal", "preference", "contact_alias", "note")
        ),
        SkillParam(
            name = "content",
            description = "Fact to remember, or for contact_alias the exact contact name in phonebook"
        ),
        SkillParam(
            name = "alias_key",
            description = "Optional short nickname (e.g. 'maa', 'bhai', 'boss') when saving a contact_alias",
            required = false
        )
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val category = args.get("category")?.asString ?: "personal"
        val content = args.get("content")?.asString?.trim().orEmpty()
        val aliasKey = args.get("alias_key")?.asString?.trim()
        if (content.isEmpty()) return SkillResult(false, "Memory content cannot be empty.")

        memoryDb.addMemory(category, content, aliasKey)
        return SkillResult(true, "Saved to personal memory ($category): $content")
    }
}

class RecallMemorySkill(private val memoryDb: MemoryDatabase) : AssistantSkill {
    override val name = "recall_memories"
    override val displayTitle = "Recall Memories"
    override val category = "Memory"
    override val description = "Search saved personal memories and facts by keyword, or leave query empty to get recent memories."
    override val parameters = listOf(
        SkillParam(
            name = "query",
            description = "Keyword to search in saved memories, or empty string for all recent memories",
            required = false
        )
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val query = args.get("query")?.asString?.trim().orEmpty()
        val items = if (query.isEmpty()) memoryDb.getAllMemories(20) else memoryDb.searchMemories(query)
        if (items.isEmpty()) {
            return SkillResult(true, "No matching memories found.")
        }
        val summary = items.joinToString("\n") {
            val alias = if (!it.aliasKey.isNullOrBlank()) " [alias=${it.aliasKey}]" else ""
            "- [${it.category}]$alias ${it.content}"
        }
        return SkillResult(true, "Found ${items.size} memories:\n$summary")
    }
}

class DeleteMemorySkill(private val memoryDb: MemoryDatabase) : AssistantSkill {
    override val name = "delete_memory"
    override val displayTitle = "Forget Memory"
    override val category = "Memory"
    override val description = "Delete a previously saved memory matching a keyword."
    override val parameters = listOf(
        SkillParam("query", description = "Keyword or text of the memory to forget")
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val query = args.get("query")?.asString?.trim().orEmpty()
        if (query.isEmpty()) return SkillResult(false, "Provide a keyword to delete matching memory.")
        val count = memoryDb.deleteMemoryByQuery(query)
        return SkillResult(true, "Deleted $count matching memory entries.")
    }
}
