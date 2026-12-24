// Lets a contact switch replies off for their own chat with a word, and back on with another.
package com.wareply.app.rules

/** A chat that opted out: its key, a short label to show the owner (may be empty) and when it opted out (0 when unknown). */
data class OptedOutChat(val key: String, val label: String, val at: Long) {
    /** The name to show: the saved label, or the name in a name-based key. */
    val displayName: String
        get() = label.ifBlank { if (key.startsWith("d:") || key.startsWith("g:")) key.drop(2) else "" }
}

/** The chats that opted out. Entries stay until explicitly removed. */
class OptOuts {
    private class Entry(val label: String, val at: Long)

    private val chats = LinkedHashMap<String, Entry>()

    operator fun contains(chat: String) = chat in chats

    fun add(chat: String, label: String = "", at: Long = 0L) {
        chats.remove(chat)
        chats[chat] = Entry(ReplyLog.label(label), at)
    }

    fun remove(chat: String) = chats.remove(chat) != null

    fun clear() = chats.clear()

    fun toList(): List<String> = chats.keys.toList()

    /** Every opted-out chat, the latest first. */
    fun entries(): List<OptedOutChat> = chats.map { (key, entry) -> OptedOutChat(key, entry.label, entry.at) }.asReversed()

    val size get() = chats.size

    companion object {
        const val MAX_WORD = 64
        const val MAX_KEY = 140
    }
}

enum class OptCommand { STOP, RESUME }

object OptOut {
    /** The word a message says, if any. The whole message must be the word, ignoring case, accents and spacing. */
    fun command(stopWord: String, resumeWord: String, message: String): OptCommand? {
        val text = TextMatcher.normalize(message)
        if (text.isEmpty()) return null
        val stop = TextMatcher.normalize(stopWord).take(OptOuts.MAX_WORD)
        val resume = TextMatcher.normalize(resumeWord).take(OptOuts.MAX_WORD)
        return when {
            resume.isNotEmpty() && text == resume -> OptCommand.RESUME
            stop.isNotEmpty() && text == stop -> OptCommand.STOP
            else -> null
        }
    }
}
