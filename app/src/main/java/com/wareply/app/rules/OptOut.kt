// Lets a contact switch replies off for their own chat with a word, and back on with another.
package com.wareply.app.rules

/** A chat that opted out: its key, a short label to show the owner (may be empty) and when it opted out (0 when unknown). */
data class OptedOutChat(val key: String, val label: String, val at: Long) {
    /** The name to show: the saved label, else the name inside an older key, else empty when there is nothing readable. */
    val displayName: String
        get() = label.ifBlank { if (key.startsWith("d:") || key.startsWith("g:")) key.drop(2) else "" }
}

/** The chats that opted out. Bounded: when full, the one that opted out longest ago is forgotten. */
class OptOuts(initial: Collection<String> = emptyList()) {
    private class Entry(val label: String, val at: Long)

    private val chats = LinkedHashMap<String, Entry>()

    init { initial.forEach { add(it) } }

    operator fun contains(chat: String) = chat in chats

    fun add(chat: String, label: String = "", at: Long = 0L) {
        chats.remove(chat)
        chats[chat] = Entry(ReplyLog.label(label), at)
        while (chats.size > MAX_CHATS) chats.remove(chats.keys.first())
    }

    fun remove(chat: String) = chats.remove(chat) != null

    fun clear() = chats.clear()

    /** Moves an opt-out from [old] to [new] keeping its label and date. True when [old] had opted out. */
    fun rename(old: String, new: String): Boolean {
        if (old == new) return false
        val entry = chats.remove(old) ?: return false
        add(new, entry.label, entry.at)
        return true
    }

    /**
     * Copies an opt-out from [old] to [new], keeping [old]. True when [old] had opted out and [new] had not.
     * Two chats can share one name-based key, so the old entry must stay for the other chat to find.
     * Only an opt-out made before [before] is copied (one with an unknown date counts as older).
     */
    fun copy(old: String, new: String, before: Long = Long.MAX_VALUE): Boolean {
        if (old == new || new in chats) return false
        val entry = chats[old] ?: return false
        if (entry.at >= before) return false
        add(new, entry.label, entry.at)
        return true
    }

    fun toList(): List<String> = chats.keys.toList()

    /** Every opted-out chat, the latest first. */
    fun entries(): List<OptedOutChat> = chats.map { (key, entry) -> OptedOutChat(key, entry.label, entry.at) }.asReversed()

    /** The text kept on the phone: one chat per line, as key, date and label separated by tabs. */
    fun encoded(): String = chats.entries.joinToString("\n") { (key, entry) -> "$key\t${entry.at}\t${entry.label}" }.take(MAX_STORED)

    val size get() = chats.size

    companion object {
        const val MAX_CHATS = 500
        const val MAX_WORD = 64
        const val MAX_KEY = 140
        const val MAX_STORED = MAX_CHATS * (MAX_KEY + 20 + ReplyLog.MAX_LABEL + 2)

        /** Keys only, without labels or dates. */
        fun encode(chats: List<String>): String = chats.joinToString("\n").take(MAX_STORED)

        /** Reads both the older format (one key per line) and the current one. Bad lines are skipped. */
        fun decode(text: String): OptOuts {
            val result = OptOuts()
            text.take(MAX_STORED).split('\n').takeLast(MAX_CHATS).forEach { line ->
                val parts = line.split('\t', limit = 3)
                val key = parts[0]
                if (key.isNotBlank() && key.length <= MAX_KEY) {
                    result.add(key, parts.getOrNull(2).orEmpty(), parts.getOrNull(1)?.toLongOrNull() ?: 0L)
                }
            }
            return result
        }
    }
}

enum class OptCommand { STOP, RESUME }

object OptOut {
    /** The word a message says, if any. The whole message must be the word, ignoring case, accents and spacing. */
    fun command(stopWord: String, resumeWord: String, message: String): OptCommand? {
        val text = RuleEngine.normalize(message)
        if (text.isEmpty()) return null
        val stop = RuleEngine.normalize(stopWord).take(OptOuts.MAX_WORD)
        val resume = RuleEngine.normalize(resumeWord).take(OptOuts.MAX_WORD)
        return when {
            resume.isNotEmpty() && text == resume -> OptCommand.RESUME
            stop.isNotEmpty() && text == stop -> OptCommand.STOP
            else -> null
        }
    }
}

/**
 * Moving opt-outs from name-based keys to chat ids. A name-based opt-out stays in place for chats without an id, but it is
 * copied to a chat with an id only while the move is new: otherwise every future chat with that name, years later, would
 * start out opted out because of someone else.
 */
object ChatIdMigration {
    /** How long after chat ids came into use a name-based opt-out is still copied to a chat with an id. */
    const val WINDOW_MS = 30L * 24 * 60 * 60 * 1000

    /**
     * Copies [chat]'s name-based opt-out to its id-based key when the opt-out was made before ids came into use at [since]
     * and [now] is still inside [WINDOW_MS] after that. True when it copied.
     */
    fun copyOptOut(chats: OptOuts, chat: Conversation, since: Long, now: Long): Boolean {
        if (chat.id == null || since <= 0L || now < since || now - since >= WINDOW_MS) return false
        return chats.copy(chat.legacyKey, chat.key, before = since)
    }
}
