// Decides which rule answers a message and builds the reply text. Pure logic, no Android APIs.
package com.wareply.app.rules

import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import kotlin.random.Random

enum class MatchResult {
    MATCH,
    NO_MATCH,
    INVALID,
}

/** Why a rule cannot be saved. */
enum class RuleProblem {
    TRIGGER_REQUIRED,
    TRIGGER_INVALID,
    REPLY_REQUIRED,
    NAME_INVALID,
    DAYS_REQUIRED,

    /** The sheet link is not a Google Sheets publish or export link. Checked where the web code is visible. */
    SHEET_INVALID,
}

/** What WAReply remembers about earlier replies, so rules can pause and greet new chats. */
interface ReplyHistory {
    /** True when WAReply has never answered this chat. */
    fun isNewChat(chatKey: String): Boolean

    /** When this rule last answered this chat, in epoch milliseconds. */
    fun lastReply(ruleId: String, chatKey: String): Long?

    /** The rule that answered this chat most recently, and when. */
    fun lastRule(chatKey: String): Pair<String, Long>?

    /** True when a rule set to answer once per chat has already answered this chat. */
    fun answeredOnce(ruleId: String, chatKey: String): Boolean = lastReply(ruleId, chatKey) != null
}

/** The result of checking one rule against one message, in the order the checks run. */
@Serializable
enum class Verdict {
    DISABLED,
    SNOOZED,
    INVALID,
    NOT_NEW_CHAT,
    OUTSIDE_SCHEDULE,
    PHONE_STATE,
    CHAT_NOT_ALLOWED,
    PAUSED,
    NO_TEXT_MATCH,

    /** Everything matched, but the rule answers only some messages and this one was not picked. */
    SKIPPED_BY_CHANCE,
    MATCH,
}

/** The rule chosen for a message, with the texts to send and the wait before sending. */
data class PlannedReply(val rule: Rule, val texts: List<String>, val delaySeconds: Int)

object RuleEngine {
    fun problems(rule: Rule): List<RuleProblem> = buildList {
        if (rule.kind == TriggerKind.TEXT) {
            when {
                rule.trigger.length > Rule.MAX_TRIGGER -> add(RuleProblem.TRIGGER_INVALID)

                rule.matchType == MatchType.REGEX && rule.trigger.isBlank() -> add(RuleProblem.TRIGGER_REQUIRED)

                rule.matchType == MatchType.REGEX && TextMatcher.evaluate(rule.trigger, "") == MatchResult.INVALID ->
                    add(RuleProblem.TRIGGER_INVALID)

                rule.matchType != MatchType.REGEX && TextMatcher.keywords(rule.trigger).isEmpty() ->
                    add(RuleProblem.TRIGGER_REQUIRED)
            }
        }
        if (!rule.silent && (rule.replies.none { it.isNotBlank() } || rule.replies.any { it.length > Rule.MAX_REPLY })) {
            add(RuleProblem.REPLY_REQUIRED)
        }
        if ((rule.only + rule.ignore).any { it.trimStart().startsWith('+') && '*' !in it && ChatMatcher.phoneNumber(it) == null }) {
            add(RuleProblem.NAME_INVALID)
        }
        if (rule.schedule != null && RuleTimes.times(rule).any { it.days.isEmpty() }) add(RuleProblem.DAYS_REQUIRED)
    }

    /**
     * Follow-ups whose parent was the last rule to answer this chat, while their time limit runs.
     * Like the options of a menu, they only make sense right after that reply.
     */
    fun activeFollowUps(rules: List<Rule>, chatKey: String, nowMillis: Long, history: ReplyHistory): List<Rule> {
        val (lastId, at) = history.lastRule(chatKey) ?: return emptyList()
        // A rule set to "go to" another rule hands the chat to that rule's follow-ups.
        val parent = rules.firstOrNull { it.id == lastId }?.goTo?.takeIf { target -> rules.any { it.id == target } } ?: lastId
        return rules.filter { it.parentId == parent && nowMillis - at in 0 until it.followUpMinutes * 60_000L }
    }

    /**
     * The rule that answers this message right now: an active follow-up first, otherwise the first
     * top-level rule in the user's order.
     */
    fun select(
        rules: List<Rule>,
        chat: Conversation,
        body: String,
        now: LocalDateTime,
        nowMillis: Long,
        history: ReplyHistory,
        phone: Set<PhoneState> = emptySet(),
        random: Random = Random.Default,
    ): Rule? = decide(rules, chat, body, now, nowMillis, history, phone, random).first

    /** Selects a rule and, when nothing matches, keeps the furthest check reached in one pass. */
    internal fun decide(
        rules: List<Rule>,
        chat: Conversation,
        body: String,
        now: LocalDateTime,
        nowMillis: Long,
        history: ReplyHistory,
        phone: Set<PhoneState> = emptySet(),
        random: Random = Random.Default,
    ): Pair<Rule?, Verdict?> {
        val newChat = history.isNewChat(chat.key)
        val candidates = activeFollowUps(rules, chat.key, nowMillis, history).asSequence() +
            rules.asSequence().filter { !it.isFollowUp }
        var closest: Verdict? = null
        for (rule in candidates) {
            var result = verdict(rule, chat, body, now, nowMillis, history, newChat, phone)
            // The roll happens only once everything else matched, so a skipped message falls to the next rule.
            if (result == Verdict.MATCH && !picked(rule, random)) result = Verdict.SKIPPED_BY_CHANCE
            if (result == Verdict.MATCH) return rule to null
            if (closest == null || result.ordinal > closest.ordinal) closest = result
        }
        return null to closest
    }

    /** Whether a rule that answers only some messages answers this one. */
    internal fun picked(rule: Rule, random: Random): Boolean {
        val chance = rule.chance.coerceIn(Rule.MIN_CHANCE, Rule.MAX_CHANCE)
        return chance >= Rule.MAX_CHANCE || random.nextInt(Rule.MAX_CHANCE) < chance
    }

    /** What happened to one rule for a message: the first check it failed, or [Verdict.MATCH]. */
    fun verdict(
        rule: Rule,
        chat: Conversation,
        body: String,
        now: LocalDateTime,
        nowMillis: Long,
        history: ReplyHistory,
        newChat: Boolean = history.isNewChat(chat.key),
        phone: Set<PhoneState> = emptySet(),
    ): Verdict = when {
        !rule.enabled -> Verdict.DISABLED
        RuleTimes.snoozed(rule, nowMillis) -> Verdict.SNOOZED
        problems(rule).isNotEmpty() -> Verdict.INVALID
        rule.kind == TriggerKind.FIRST_MESSAGE && !newChat -> Verdict.NOT_NEW_CHAT
        !RuleTimes.inSchedule(rule, now) -> Verdict.OUTSIDE_SCHEDULE
        !phone.containsAll(rule.phone) -> Verdict.PHONE_STATE
        !ChatMatcher.appliesTo(rule, chat) -> Verdict.CHAT_NOT_ALLOWED
        RuleTimes.paused(rule, chat, now, nowMillis, history) -> Verdict.PAUSED
        TextMatcher.matchesText(rule, body) != MatchResult.MATCH -> Verdict.NO_TEXT_MATCH
        else -> Verdict.MATCH
    }

    /** Every rule [select] would consider, in its order, with its verdict. Used to explain a missing reply. */
    fun explain(
        rules: List<Rule>,
        chat: Conversation,
        body: String,
        now: LocalDateTime,
        nowMillis: Long,
        history: ReplyHistory,
        phone: Set<PhoneState> = emptySet(),
    ): List<Pair<Rule, Verdict>> {
        val newChat = history.isNewChat(chat.key)
        val candidates = activeFollowUps(rules, chat.key, nowMillis, history) + rules.filter { !it.isFollowUp }
        return candidates.map { it to verdict(it, chat, body, now, nowMillis, history, newChat, phone) }
    }

    /** The verdict that got furthest through the checks, or null when there is no rule or one matched. */
    fun closest(verdicts: List<Verdict>): Verdict? =
        if (Verdict.MATCH in verdicts) null else verdicts.maxByOrNull { it.ordinal }
}
