// An app-wide "never reply" filter: messages that fit any entry get no reply, whatever the rules say.
package com.wareply.app.rules

object NeverReply {
    const val MAX_ENTRIES = 20
    const val MAX_ENTRY = 64
    const val MAX_TEXT = MAX_ENTRIES * (MAX_ENTRY + 1)

    /** Entries separated by commas or new lines. Blank ones are dropped and the rest are limited in number and length. */
    fun parse(text: String): List<String> =
        text.split(',', '\n')
            .map { RuleEngine.normalize(it).take(MAX_ENTRY) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_ENTRIES)

    /** An entry fits the whole message, where * stands for any text. Case, accents and spacing are ignored. */
    fun matches(entries: List<String>, message: String): Boolean {
        if (entries.isEmpty()) return false
        val text = RuleEngine.normalize(message)
        return entries.any { RuleEngine.wildcard(it, text) }
    }
}
