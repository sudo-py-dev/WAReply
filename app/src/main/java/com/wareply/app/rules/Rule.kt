// The user-authored reply rule and its options, stored as JSON on the device.
package com.wareply.app.rules

import kotlinx.serialization.Serializable
import java.security.MessageDigest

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

/** A state of the phone a rule can require before it answers. All the chosen ones must hold. */
@Serializable
enum class PhoneState {
    /** The screen is off or the lock screen shows. */
    LOCKED,
    CHARGING,

    /** The ringer is on silent or vibrate. */
    SILENT,
    DO_NOT_DISTURB,
    CAR_MODE,
}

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
    /** Further time windows besides [schedule]; the rule answers inside any of them. Ignored without [schedule]. */
    val moreTimes: List<Schedule> = emptyList(),
    /**
     * After replying in a chat, stay quiet there until this time of day (minutes from midnight).
     * -1 means off. Takes the place of [pauseMinutes].
     */
    val pauseUntil: Int = -1,
    /** In percent: the share of matching messages this rule answers, picked at random. 100 answers all. */
    val chance: Int = 100,
    /** The rule answers only while the phone is in all of these states. Empty means any state. */
    val phone: Set<PhoneState> = emptySet(),
    /** Show a separate notification each time this rule answers, such as when someone asks for a person. */
    val notify: Boolean = false,
    /** A short label to group and find rules, such as "Work". */
    val label: String = "",
    /** Chat apps this rule answers in, as [APP_KINDS] names. Empty means every enabled app. */
    val apps: Set<String> = emptySet(),
    /** After this rule replies, the follow-ups of this other rule answer instead of its own, like a menu that loops back. */
    val goTo: String? = null,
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
    /** Ask the user's own Dialogflow ES agent for the reply. Needs the service account in Settings (github build only). */
    val dialogflow: Boolean = false,
    /**
     * Turned off by an update that changed who the rule answers (see [WhoReview]). The rule says so on Home and in the
     * editor until the user opens its Who page.
     */
    val reviewWho: Boolean = false,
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
        const val MAX_TIMES = 7
        const val MIN_CHANCE = 1
        const val MAX_CHANCE = 100
        const val MAX_LABEL = 30
        const val MAX_URL = 512
        const val MAX_WEB_HEADERS = 1024
        const val MAX_AI_PROMPT = 500

        /** The chat apps a rule can be limited to: WhatsApp, WhatsApp Business, and their clones. */
        val APP_KINDS = setOf("WHATSAPP", "BUSINESS", "CLONE")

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
    /** Which chat app the message came from, as a [Rule.APP_KINDS] name, when known. */
    val app: String? = null,
    /**
     * The id the chat app gives this chat (its notification shortcut or locus id), when it gives one. It stays the same when
     * a contact or group is renamed, so it is the first choice for [key].
     */
    val id: String? = null,
    /**
     * The package of the chat app that posted the message. Two clones share the [app] kind CLONE, so the package, not the
     * kind, tells their chats apart in [key].
     */
    val source: String? = null,
) {
    /**
     * A stable key for this chat, used for pauses, opt-outs and first-message tracking. An id only means something inside the app
     * that gave it, so the app's package is part of the key: the same id from two apps, clones included, is two chats.
     */
    val key: String
        get() = id?.let { "i:$scope/$it" } ?: legacyKey

    /** The package, or a short hash of it when it is too long for the key to fit the opt-out list; the kind without a package. */
    private val scope: String
        get() {
            val pkg = source ?: return app.orEmpty()
            if (pkg.length <= MAX_SOURCE) return pkg
            val hash = MessageDigest.getInstance("SHA-256").digest(pkg.toByteArray())
            return "#" + hash.take(8).joinToString("") { "%02x".format(it) }
        }

    /** The key built from names and numbers alone: used when there is no [id], and to find history saved before ids were used. */
    val legacyKey: String
        get() = if (group) "g:${title.orEmpty()}" else "d:${number ?: sender.orEmpty()}"

    /**
     * The sender's number inside a private chat's id, such as "972501234567@s.whatsapp.net". Saved contacts show a name,
     * and WhatsApp rarely sends a tel: address, so this is often the only number there is. Hidden-number ids ("@lid") and
     * group ids hold no phone number and give null.
     */
    val idNumber: String?
        get() {
            val chatId = id ?: return null
            if (group || ChatIdShape.of(chatId) != ChatIdShape.PHONE) return null
            return ChatMatcher.phoneNumber("+" + chatId.substringBefore('@'))
        }

    /** Every number known for the sender: from the notification, from the chat id, or a sender shown as a number. */
    val numbers: List<String>
        get() = listOfNotNull(number, idNumber, sender?.let(ChatMatcher::phoneNumber)).distinct()

    companion object {
        /** Longest chat id kept; a longer one is ignored so a stored key stays within the opt-out list limit. */
        const val MAX_ID = 100

        /** Longest package kept as it is in [key]: "i:", the package, "/" and the id fit [OptOuts.MAX_KEY]. */
        internal const val MAX_SOURCE = OptOuts.MAX_KEY - MAX_ID - 3
    }
}
