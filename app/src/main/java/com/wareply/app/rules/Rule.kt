// The user-authored reply rule and its options, stored as JSON on the device.
package com.wareply.app.rules

import kotlinx.serialization.Serializable

/** What makes a rule answer. */
@Serializable
enum class TriggerKind {
    /** Every message, for example while busy. */
    ANY,

    /** Messages whose text matches [Rule.trigger]. */
    TEXT,

    /** The first message from a chat WAReply has not answered before. */
    FIRST_MESSAGE,
}

/** How [Rule.trigger] is compared with the message text. */
@Serializable
enum class MatchType {
    EXACT,
    CONTAINS,
    STARTS_WITH,
    ENDS_WITH,

    /** Keywords may use * for any text, such as "price*today". The whole message must fit. */
    WILDCARD,

    /** The whole message is close to a keyword, so typos still match. See [Rule.similarity]. */
    SIMILAR,
    REGEX,
}

/** Which kind of chat a rule answers. */
@Serializable
enum class ChatScope {
    DIRECT,
    GROUPS,
    ALL,
}

/** Which senders a rule answers in direct chats. */
@Serializable
enum class ContactFilter {
    EVERYONE,
    SAVED,
    UNKNOWN,
}

/** Whether a rule sends all of its replies or one picked at random. */
@Serializable
enum class ReplyMode {
    ALL,
    RANDOM,
}

/**
 * Days use ISO numbers (1 is Monday). Minutes count from midnight. When [start] equals [end] the
 * rule is active all day; when [end] is earlier the window runs past midnight.
 */
@Serializable
data class Schedule(
    val days: Set<Int> = (1..7).toSet(),
    val start: Int = 9 * 60,
    val end: Int = 17 * 60,
)

@Serializable
data class Rule(
    val id: String,
    val name: String = "",
    val enabled: Boolean = true,
    val kind: TriggerKind = TriggerKind.TEXT,
    val matchType: MatchType = MatchType.CONTAINS,
    /** Comma-separated keywords, or a single RE2 pattern for [MatchType.REGEX]. */
    val trigger: String = "",
    /** For [MatchType.SIMILAR]: how close, in percent, the message must be to a keyword. */
    val similarity: Int = DEFAULT_SIMILARITY,
    val replies: List<String> = listOf(""),
    val replyMode: ReplyMode = ReplyMode.ALL,
    val chats: ChatScope = ChatScope.DIRECT,
    val contacts: ContactFilter = ContactFilter.EVERYONE,
    /** When not empty, only these chats get a reply. Names, group names or +numbers. */
    val only: List<String> = emptyList(),
    /** These chats never get a reply, even when listed in [only]. */
    val ignore: List<String> = emptyList(),
    val delayMin: Int = 0,
    val delayMax: Int = 0,
    /** When this rule answers, drop the replies other rules still have waiting for the same chat. */
    val cancelPending: Boolean = false,
    /** After replying in a chat, stay quiet there for this many minutes. 0 means off. */
    val pauseMinutes: Int = 0,
    /** Answer each chat only once, ever. Takes the place of [pauseMinutes]. */
    val once: Boolean = false,
    /** An exception: matching messages get no reply, and no rule below this one answers them. */
    val silent: Boolean = false,
    val schedule: Schedule? = null,
    /** The rule stays quiet until this time (epoch milliseconds). 0 means not paused. */
    val snoozedUntil: Long = 0L,
    /** Set for a follow-up: it answers only right after this parent rule replied in the chat. */
    val parentId: String? = null,
    /** How long after the parent's reply a follow-up still answers, like a menu that expires. */
    val followUpMinutes: Int = 10,
    /** Optional https address that picks the reply (github build only). The replies above are the fallback. */
    val webUrl: String = "",
    /** Extra headers for [webUrl], one "Name: value" per line, such as a token for the user's server. */
    val webHeaders: String = "",
    /** Optional published Google Sheet (CSV): keyword and reply rows that pick the reply (github build only). */
    val sheetUrl: String = "",
    /** Optional instructions for an AI reply, such as "Answer as a bakery." Needs the AI key in Settings (github build only). */
    val aiPrompt: String = "",
) {
    val isFollowUp: Boolean get() = parentId != null

    companion object {
        const val MAX_DEPTH = 4
        const val MAX_RULES = 50
        const val MAX_NAME = 60
        const val MAX_TRIGGER = 256
        const val MAX_REPLY = 1000
        const val MAX_REPLIES = 5
        const val MAX_NAMES = 50
        const val MAX_NAME_ENTRY = 128
        const val MAX_DELAY = 300
        const val MAX_PAUSE = 7 * 24 * 60
        const val MAX_MESSAGE = 2048
        const val MIN_SIMILARITY = 50
        const val DEFAULT_SIMILARITY = 75
        const val MAX_SIMILARITY = 100
        const val MAX_CAPTURES = 9

        /** The longest a rule can be paused for. */
        const val MAX_SNOOZE_MS = 31L * 24 * 60 * 60 * 1000
    }
}

/** What the notification tells us about the chat a message came from. */
data class Conversation(
    val group: Boolean,
    /** Group title for group chats, otherwise null. */
    val title: String?,
    /** Display name of the sender as WhatsApp shows it. */
    val sender: String?,
    /** International number of the sender when WhatsApp exposes it. */
    val number: String?,
) {
    /** A stable key for this chat, used for pauses and first-message tracking. */
    val key: String
        get() = if (group) "g:${title.orEmpty()}" else "d:${number ?: sender.orEmpty()}"
}
