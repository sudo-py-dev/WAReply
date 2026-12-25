// One entry of a rule's chat list. A picked contact is kept as its name and number together, "Dana | +972501234567", so it
// still matches when WhatsApp shows the name for one message and the number for another. Plain names and numbers work as before.
package com.wareply.app.rules

object ChatEntry {
    private const val SEPARATOR = " | "

    /** A name and an international number as one entry; either one alone is kept as it is. Null when neither is usable. */
    fun compose(name: String?, number: String?): String? {
        val phone = number?.let(ChatMatcher::phoneNumber)
        val label = name?.trim()?.takeIf { it.isNotEmpty() && it.length <= Rule.MAX_NAME_ENTRY }
        return when {
            label != null && phone != null ->
                // The whole entry must fit the stored limit, so a very long name is cut, never the number.
                label.take(Rule.MAX_NAME_ENTRY - SEPARATOR.length - phone.length) + SEPARATOR + phone

            else -> label ?: phone
        }
    }

    /**
     * The international number for a picked contact: the one the contacts app already normalized, else the saved one when
     * it has a country code, else the saved one passed through [toInternational] (which adds the phone's country code to a
     * local number such as 050-123-4567). Null when none of them is a valid international number.
     */
    fun bestNumber(normalized: String?, raw: String?, toInternational: (String) -> String?): String? =
        normalized?.let(ChatMatcher::phoneNumber)
            ?: raw?.let(ChatMatcher::phoneNumber)
            ?: raw?.takeIf { it.isNotBlank() && it.length <= Rule.MAX_NAME_ENTRY }?.let(toInternational)?.let(ChatMatcher::phoneNumber)

    /** The name part: the text before the number of a combined entry, or the entry itself. */
    fun name(entry: String): String = split(entry).first

    /** The number part of a combined entry, or of an entry that is only a number; null for a name. */
    fun number(entry: String): String? = split(entry).second ?: ChatMatcher.phoneNumber(entry)

    /** What to compare a chat with: the name and the number of a combined entry, or the entry itself. */
    fun parts(entry: String): List<String> = split(entry).let { (name, number) -> if (number == null) listOf(entry) else listOf(name, number) }

    private fun split(entry: String): Pair<String, String?> {
        val at = entry.lastIndexOf(SEPARATOR)
        if (at <= 0) return entry to null
        val tail = entry.substring(at + SEPARATOR.length).trim()
        val phone = tail.takeIf { it.startsWith('+') }?.let(ChatMatcher::phoneNumber) ?: return entry to null
        return entry.substring(0, at).trim() to phone
    }
}
