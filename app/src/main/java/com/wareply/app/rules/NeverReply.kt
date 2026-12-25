// An app-wide "never reply" filter: messages that fit any entry get no reply, whatever the rules say.
package com.wareply.app.rules

import kotlinx.serialization.json.Json

object NeverReply {
    const val MAX_ENTRIES = 20
    const val MAX_ENTRY = 64
    private const val MAX_STORED_TEXT = MAX_ENTRIES * (MAX_ENTRY * 6 + 3) + 2

    /** Reads the original comma- and newline-separated preference. */
    fun parse(text: String): List<String> =
        text.split(',', '\n')
            .map(::matchingKey)
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_ENTRIES)

    fun matchingKey(entry: String): String = TextMatcher.normalize(entry).take(MAX_ENTRY)

    fun encode(entries: List<String>): String = Json.encodeToString(clean(entries))

    fun decode(stored: String): List<String> {
        if (stored.length > MAX_STORED_TEXT) return emptyList()
        return try {
            clean(Json.decodeFromString<List<String>>(stored))
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun clean(entries: List<String>): List<String> =
        entries.asSequence()
            .map { it.trim().take(MAX_ENTRY) }
            .filter { matchingKey(it).isNotEmpty() }
            .distinctBy(::matchingKey)
            .take(MAX_ENTRIES)
            .toList()

    /** An entry fits the whole message, where * stands for any text. Case, accents and spacing are ignored. */
    fun matches(entries: List<String>, message: String): Boolean {
        if (entries.isEmpty()) return false
        val text = TextMatcher.normalize(message)
        return entries.any { TextMatcher.wildcard(matchingKey(it), text) }
    }
}
