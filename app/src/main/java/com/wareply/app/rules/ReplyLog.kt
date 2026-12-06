// A short list of recent messages and what WAReply did with each. Pure logic, no Android APIs.
// It never holds message text: only a time, a chat label, an outcome and the rule involved.
package com.wareply.app.rules

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What WAReply did with a message it could read. */
@Serializable
enum class Outcome {
    REPLIED,
    AUTOMATION_OFF,
    COOLDOWN,
    RATE_LIMIT,
    NO_RULE,
    NO_REPLY_BUTTON,

    /** A "don't reply" rule caught the message on purpose. */
    EXCEPTION,

    /** The app-wide never-reply filter caught the message. */
    FILTERED,

    /** The chat asked for no replies. */
    OPTED_OUT,

    /** A reply of several messages was cut short: the chat app withdrew its Reply button after some of them were sent. */
    PARTIAL_REPLY,
}

@Serializable
data class LogEntry(
    /** Epoch milliseconds. */
    val at: Long,
    /** The sender, or the group title for group chats. */
    val chat: String,
    val group: Boolean = false,
    val outcome: Outcome,
    /** The rule that answered, for [Outcome.REPLIED]. */
    val ruleName: String? = null,
    /** For [Outcome.NO_RULE]: the check that got furthest. */
    val verdict: Verdict? = null,
    /** For [Outcome.PARTIAL_REPLY]: how many messages were sent, and how many the reply had. */
    val partsSent: Int = 0,
    val partsTotal: Int = 0,
    /** For [Outcome.REPLIED]: the online source (web, AI, sheet, Dialogflow) failed, so the rule's own replies were sent. */
    val fallback: Boolean = false,
)

object ReplyLog {
    const val MAX_ENTRIES = 100
    const val MAX_LABEL = 40

    /** 100 entries with 40 character labels come to about 20,000 characters. */
    internal const val MAX_JSON_CHARS = 128 * 1024

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    /** A short label without line breaks or control characters. */
    fun label(text: String?): String =
        text.orEmpty().filterNot { it.isISOControl() }.trim().take(MAX_LABEL)

    /** [entries] with [entry] first (newest first), capped at [MAX_ENTRIES]. */
    fun add(entries: List<LogEntry>, entry: LogEntry): List<LogEntry> =
        (listOf(entry) + entries).take(MAX_ENTRIES)

    fun encode(entries: List<LogEntry>): String =
        json.encodeToString(entries.take(MAX_ENTRIES).map(::clean))

    /** Stored data is untrusted: anything unreadable is dropped, and the result is newest first. */
    fun decode(encoded: String?): List<LogEntry> {
        if (encoded.isNullOrBlank() || !boundedJson(encoded, MAX_JSON_CHARS, 4, 2_000)) return emptyList()
        return try {
            json.decodeFromString<List<LogEntry>>(encoded)
                .map(::clean)
                .sortedByDescending { it.at }
                .take(MAX_ENTRIES)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun clean(entry: LogEntry): LogEntry =
        entry.copy(chat = label(entry.chat), ruleName = entry.ruleName?.let(::label))
}
