package com.personal.jarvis.core.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class MemoryItem(
    val id: Long,
    val category: String,
    val content: String,
    val aliasKey: String?,
    val createdAt: Long
)

/**
 * Local SQLite long-term memory database so the assistant remembers user facts,
 * preferences, and contact nicknames across sessions.
 */
class MemoryDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "jarvis_memory.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE memories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                content TEXT NOT NULL,
                alias_key TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS memories")
        onCreate(db)
    }

    fun addMemory(category: String, content: String, aliasKey: String? = null): Long {
        val values = ContentValues().apply {
            put("category", category.lowercase().trim())
            put("content", content.trim())
            put("alias_key", aliasKey?.lowercase()?.trim())
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insert("memories", null, values)
    }

    fun getAllMemories(limit: Int = 50): List<MemoryItem> {
        val list = mutableListOf<MemoryItem>()
        readableDatabase.rawQuery(
            "SELECT id, category, content, alias_key, created_at FROM memories ORDER BY created_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    MemoryItem(
                        id = cursor.getLong(0),
                        category = cursor.getString(1),
                        content = cursor.getString(2),
                        aliasKey = cursor.getString(3),
                        createdAt = cursor.getLong(4)
                    )
                )
            }
        }
        return list
    }

    fun searchMemories(query: String): List<MemoryItem> {
        val like = "%${query.trim()}%"
        val list = mutableListOf<MemoryItem>()
        readableDatabase.rawQuery(
            "SELECT id, category, content, alias_key, created_at FROM memories WHERE content LIKE ? OR category LIKE ? OR alias_key LIKE ? ORDER BY created_at DESC LIMIT 20",
            arrayOf(like, like, like)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    MemoryItem(
                        id = cursor.getLong(0),
                        category = cursor.getString(1),
                        content = cursor.getString(2),
                        aliasKey = cursor.getString(3),
                        createdAt = cursor.getLong(4)
                    )
                )
            }
        }
        return list
    }

    /**
     * Resolves relationship aliases like "maa" -> "Sunita Sharma" stored in memory.
     */
    fun findAliasTarget(alias: String): String? {
        val key = alias.lowercase().trim()
        readableDatabase.rawQuery(
            "SELECT content FROM memories WHERE alias_key = ? ORDER BY created_at DESC LIMIT 1",
            arrayOf(key)
        ).use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return null
    }

    fun deleteMemoryById(id: Long): Int {
        return writableDatabase.delete("memories", "id = ?", arrayOf(id.toString()))
    }

    fun deleteMemoryByQuery(query: String): Int {
        val like = "%${query.trim()}%"
        return writableDatabase.delete("memories", "content LIKE ? OR alias_key LIKE ?", arrayOf(like, like))
    }
}
