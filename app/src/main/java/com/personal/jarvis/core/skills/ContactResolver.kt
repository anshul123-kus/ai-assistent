package com.personal.jarvis.core.skills

import android.content.Context
import android.provider.ContactsContract
import com.personal.jarvis.core.data.MemoryDatabase

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

/**
 * Shared contact lookup helper used by calling and messaging skills.
 * Supports phone numbers, fuzzy name matching, and relationship aliases saved in MemoryDatabase.
 */
object ContactResolver {

    fun resolve(query: String, context: Context, memoryDb: MemoryDatabase): List<ContactMatch> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Direct phone number input
        val digitsOnly = trimmed.filter { it.isDigit() || it == '+' }
        if (digitsOnly.count { it.isDigit() } >= 7 && trimmed.all { it.isDigit() || it in "+- ()" }) {
            return listOf(ContactMatch(displayName = trimmed, phoneNumber = digitsOnly))
        }

        // Check if user saved a nickname/alias in personal memory (e.g. "maa" -> "Sunita")
        val aliasTarget = memoryDb.findAliasTarget(trimmed)
        val searchTerms = buildList {
            if (!aliasTarget.isNullOrBlank()) add(aliasTarget.trim().lowercase())
            add(trimmed.lowercase())
        }

        val allContacts = loadPhoneContacts(context)
        for (term in searchTerms) {
            val exact = allContacts.filter { it.displayName.equals(term, ignoreCase = true) }
            if (exact.isNotEmpty()) return exact.distinctBy { normalizeNumber(it.phoneNumber) }

            val startsWith = allContacts.filter { it.displayName.lowercase().startsWith(term) }
            if (startsWith.isNotEmpty()) return startsWith.distinctBy { normalizeNumber(it.phoneNumber) }

            val contains = allContacts.filter { it.displayName.lowercase().contains(term) }
            if (contains.isNotEmpty()) return contains.distinctBy { normalizeNumber(it.phoneNumber) }

            // Word-level match (e.g. "Rahul Sharma" matches "sharma")
            val words = term.split(" ").filter { it.length >= 2 }
            if (words.isNotEmpty()) {
                val wordMatches = allContacts.filter { contact ->
                    val lower = contact.displayName.lowercase()
                    words.all { lower.contains(it) }
                }
                if (wordMatches.isNotEmpty()) return wordMatches.distinctBy { normalizeNumber(it.phoneNumber) }
            }
        }
        return emptyList()
    }

    fun lookupCallerName(phoneNumber: String?, context: Context): String? {
        if (phoneNumber.isNullOrBlank()) return null
        val target = normalizeNumber(phoneNumber)
        if (target.length < 6) return null
        return loadPhoneContacts(context).firstOrNull {
            val candidate = normalizeNumber(it.phoneNumber)
            candidate.endsWith(target.takeLast(10)) || target.endsWith(candidate.takeLast(10))
        }?.displayName
    }

    private fun loadPhoneContacts(context: Context): List<ContactMatch> {
        val result = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)?.trim()
                val num = cursor.getString(numIdx)?.trim()
                if (!name.isNullOrEmpty() && !num.isNullOrEmpty()) {
                    result.add(ContactMatch(name, num))
                }
            }
        }
        return result
    }

    private fun normalizeNumber(number: String): String =
        number.filter { it.isDigit() }
}
