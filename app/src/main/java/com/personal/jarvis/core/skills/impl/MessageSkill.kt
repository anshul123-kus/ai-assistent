package com.personal.jarvis.core.skills.impl

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import com.google.gson.JsonObject
import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.skills.AssistantSkill
import com.personal.jarvis.core.skills.ContactResolver
import com.personal.jarvis.core.skills.SkillParam
import com.personal.jarvis.core.skills.SkillResult
import com.personal.jarvis.service.JarvisAccessibilityService

class SendSmsSkill(private val memoryDb: MemoryDatabase) : AssistantSkill {
    override val name = "send_sms"
    override val displayTitle = "Send SMS"
    override val category = "Messaging"
    override val description = "Send an SMS text message directly to a contact or phone number."
    override val parameters = listOf(
        SkillParam("target", description = "Recipient contact name, nickname, or phone number"),
        SkillParam("message", description = "Text message body to send")
    )
    override val requiredPermissions = listOf(
        Manifest.permission.SEND_SMS,
        Manifest.permission.READ_CONTACTS
    )

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val target = args.get("target")?.asString?.trim().orEmpty()
        val message = args.get("message")?.asString?.trim().orEmpty()
        if (target.isEmpty() || message.isEmpty()) {
            return SkillResult(false, "Both recipient target and message text are required.")
        }

        val matches = ContactResolver.resolve(target, context, memoryDb)
        if (matches.isEmpty()) return SkillResult(false, "No contact found matching '$target'.")
        if (matches.size > 1) {
            val options = matches.take(4).joinToString(", ") { "${it.displayName} (${it.phoneNumber})" }
            return SkillResult(false, "Multiple contacts found: $options. Ask which one to message.")
        }

        val contact = matches.first()
        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        val parts = smsManager.divideMessage(message)
        smsManager.sendMultipartTextMessage(contact.phoneNumber, null, parts, null, null)
        return SkillResult(true, "SMS sent to ${contact.displayName}: \"$message\"")
    }
}

class SendWhatsAppSkill(private val memoryDb: MemoryDatabase) : AssistantSkill {
    override val name = "send_whatsapp"
    override val displayTitle = "Send WhatsApp Message"
    override val category = "Messaging"
    override val description = "Open WhatsApp chat with a contact and send a message (auto-sends if Accessibility Helper is enabled)."
    override val parameters = listOf(
        SkillParam("target", description = "Recipient contact name, nickname, or phone number"),
        SkillParam("message", description = "WhatsApp message text to send")
    )
    override val requiredPermissions = listOf(Manifest.permission.READ_CONTACTS)

    override suspend fun execute(args: JsonObject, context: Context): SkillResult {
        val target = args.get("target")?.asString?.trim().orEmpty()
        val message = args.get("message")?.asString?.trim().orEmpty()
        if (target.isEmpty() || message.isEmpty()) {
            return SkillResult(false, "Both recipient target and message text are required.")
        }

        val matches = ContactResolver.resolve(target, context, memoryDb)
        if (matches.isEmpty()) return SkillResult(false, "No contact found matching '$target'.")
        if (matches.size > 1) {
            val options = matches.take(4).joinToString(", ") { "${it.displayName} (${it.phoneNumber})" }
            return SkillResult(false, "Multiple contacts found: $options. Ask which one to message on WhatsApp.")
        }

        val contact = matches.first()
        var digits = contact.phoneNumber.filter { it.isDigit() }
        // Default 10-digit Indian local numbers to +91 if country code missing
        if (digits.length == 10) {
            digits = "91$digits"
        }

        // Arm accessibility auto-send if user enabled Jarvis Accessibility Helper
        JarvisAccessibilityService.armWhatsAppAutoSend()

        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)

        val autoNote = if (JarvisAccessibilityService.isRunning()) {
            "Auto-sending via WhatsApp."
        } else {
            "Opened WhatsApp with your message ready — tap Send (or enable Jarvis Accessibility Helper in Settings for hands-free auto-send)."
        }
        return SkillResult(true, "WhatsApp prepared for ${contact.displayName}. $autoNote")
    }
}
