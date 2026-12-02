package com.personal.jarvis.core.skills.impl

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.gson.JsonObject
import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.ContactResolver
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult

class CallSkill(private val memoryDb: MemoryDatabase) : AssistantSkill {
    override val name = "make_call"
    override val displayTitle = "Make Phone Call"
    override val category = "Phone"
    override val description = "Place a phone call to a contact name, nickname, or phone number."
    override val parameters = listOf(
        SkillParam(
            name = "target",
            description = "Contact name, nickname (like Maa, Bhai), or phone number to call"
        )
    )
    override val requiredPermissions = listOf(
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_CONTACTS
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val target = args.get("target")?.asString?.trim().orEmpty()
        if (target.isEmpty()) return SkillResult(false, "Please provide a contact name or phone number.")

        val matches = ContactResolver.resolve(target, context, memoryDb)
        if (matches.isEmpty()) {
            return SkillResult(false, "No contact found matching '$target'. Ask the user for the full name or number.")
        }
        if (matches.size > 1) {
            val options = matches.take(4).joinToString(", ") { "${it.displayName} (${it.phoneNumber})" }
            return SkillResult(
                false,
                "Multiple contacts matched '$target': $options. Ask the user which one to call."
            )
        }

        val contact = matches.first()
        val intent = Intent(Intent.ACTION_CALL).apply {
            data = Uri.parse("tel:${Uri.encode(contact.phoneNumber)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return SkillResult(true, "Calling ${contact.displayName} (${contact.phoneNumber}) now.")
    }
}
