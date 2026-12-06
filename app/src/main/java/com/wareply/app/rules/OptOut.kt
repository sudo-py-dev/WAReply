// Lets a contact switch replies off for their own chat with a word, and back on with another.
package com.wareply.app.rules

/** The chats that opted out. Bounded: when full, the one that opted out longest ago is forgotten. */
class OptOuts(initial: Collection<String> = emptyList()) {
    private val chats = LinkedHashSet<String>()

    init { initial.forEach(::add) }

    operator fun contains(chat: String) = chat in chats

    fun add(chat: String) {
        chats.remove(chat)
        chats.add(chat)
        while (chats.size > MAX_CHATS) chats.remove(chats.first())
    }

    fun remove(chat: String) = chats.remove(chat)

    /** Moves an opt-out from [old] to [new] keeping its place in the list. True when [old] had opted out. */
    fun rename(old: String, new: String): Boolean {
        if (old == new || old !in chats) return false
        chats.remove(old)
        add(new)
        return true
    }

    fun toList(): List<String> = chats.toList()

    val size get() = chats.size

    companion object {
        const val MAX_CHATS = 500
        const val MAX_WORD = 64
        const val MAX_STORED = MAX_CHATS * 140

        fun encode(chats: List<String>): String = chats.joinToString("\n").take(MAX_STORED)

        fun decode(text: String): OptOuts =
            OptOuts(text.take(MAX_STORED).split('\n').filter { it.isNotBlank() && it.length <= 140 }.takeLast(MAX_CHATS))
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
