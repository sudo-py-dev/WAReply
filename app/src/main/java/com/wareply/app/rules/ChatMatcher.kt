// Decides whether a rule may answer a chat: its kind, its sender and the rule's lists.
package com.wareply.app.rules

internal object ChatMatcher {
    fun phoneNumber(value: String): String? {
        if (value.length > Rule.MAX_NAME_ENTRY) return null
        // Spaces, punctuation, no-break space and invisible direction marks (LRM, RLM, LRE, PDF) that chat apps insert.
        val compact = value.filterNot { it in " -.()\u00A0\u200E\u200F\u202A\u202C" }
        if (!compact.startsWith('+') || compact.length !in 3..16) return null
        val digits = compact.drop(1).map { it.digitToIntOrNull() ?: return null }
        if (digits.firstOrNull() == 0) return null
        return digits.joinToString(separator = "", prefix = "+")
    }

    /** A sender is a saved contact when WhatsApp shows a name instead of a phone number, or a number written with a leading "~". */
    fun isSavedContact(chat: Conversation): Boolean {
        val sender = chat.sender?.trim().orEmpty()
        // WhatsApp writes "~Name" for a sender who is not in the phone's contacts, so it is never a saved name.
        if (sender.isEmpty() || sender.startsWith('~')) return false
        return phoneNumber(sender) == null
    }

    /** Whether [chat] is named in [entries]: a +number, a group name, or a contact name. */
    fun listed(entries: List<String>, chat: Conversation): Boolean = entries.flatMap(ChatEntry::parts).any { entry ->
        val number = phoneNumber(entry)
        val name = TextMatcher.normalize(entry)

        // "Tim*" names everyone whose name starts with Tim; "+972*" every number from that country.
        fun same(value: String?): Boolean =
            if ('*' in name) TextMatcher.wildcard(name, TextMatcher.normalize(value.orEmpty())) else name == TextMatcher.normalize(value.orEmpty())
        when {
            number != null -> number in chat.numbers

            name.isEmpty() || name.all { it == '*' } -> false

            name.startsWith('+') && '*' in name -> {
                val digits = name.filterNot { it in " -.()" }
                chat.numbers.any { TextMatcher.wildcard(digits, it) }
            }

            chat.group -> same(chat.title) || same(chat.sender)

            else -> same(chat.sender)
        }
    }

    fun appliesTo(rule: Rule, chat: Conversation): Boolean {
        val inScope = when (rule.chats) {
            ChatScope.DIRECT -> !chat.group
            ChatScope.GROUPS -> chat.group
            ChatScope.ALL -> true
        }
        if (!inScope) return false
        if (rule.apps.isNotEmpty() && chat.app != null && chat.app !in rule.apps) return false
        // A list of chats decides on its own who gets replies; the sender setting only applies without one.
        if (!chat.group && rule.only.isEmpty() && rule.contacts != ContactFilter.EVERYONE) {
            if (isSavedContact(chat) != (rule.contacts == ContactFilter.SAVED)) return false
        }
        if (listed(rule.ignore, chat)) return false
        return rule.only.isEmpty() || listed(rule.only, chat)
    }
}
