package com.personal.jarvis.core.skills.impl

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.gson.JsonObject
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult

class PlayYouTubeSkill : AssistantSkill {
    override val name = "play_youtube"
    override val displayTitle = "Play on YouTube"
    override val category = "Media"
    override val description = "Search and open a song, video, or topic on YouTube."
    override val parameters = listOf(
        SkillParam("query", description = "Song name, video title, or search query for YouTube")
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val query = args.get("query")?.asString?.trim().orEmpty()
        if (query.isEmpty()) return SkillResult(false, "Please provide what to play on YouTube.")

        val intent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
        return SkillResult(true, "Opened YouTube for '$query'.")
    }
}

class GoogleSearchSkill : AssistantSkill {
    override val name = "search_google"
    override val displayTitle = "Web Search"
    override val category = "Media"
    override val description = "Open Google web search in the browser for any query."
    override val parameters = listOf(
        SkillParam("query", description = "Search query")
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val query = args.get("query")?.asString?.trim().orEmpty()
        if (query.isEmpty()) return SkillResult(false, "Provide a search query.")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return SkillResult(true, "Opened Google search for '$query'.")
    }
}

class NavigateSkill : AssistantSkill {
    override val name = "navigate_to"
    override val displayTitle = "Maps Navigation"
    override val category = "Media"
    override val description = "Start turn-by-turn navigation or search a place in Google Maps."
    override val parameters = listOf(
        SkillParam("destination", description = "Place name or address to navigate to")
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val dest = args.get("destination")?.asString?.trim().orEmpty()
        if (dest.isEmpty()) return SkillResult(false, "Provide a destination.")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=${Uri.encode(dest)}")
        ).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://maps.google.com/?q=${Uri.encode(dest)}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(fallback)
        }
        return SkillResult(true, "Starting navigation to $dest.")
    }
}
