// Decides which rule answers a message and builds the reply text. Pure logic, no Android APIs.
package com.wareply.app.rules

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException
import kotlinx.serialization.Serializable
import java.text.Normalizer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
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
    internal fun acceptsIncomingText(text: CharSequence): Boolean =
        text.length in 1..Rule.MAX_MESSAGE && text.isNotBlank()

    /** Placeholders the reply text may use, in the order the editor offers them. */
    val PLACEHOLDERS = listOf(
        "{name}", "{first_name}", "{last_name}", "{group}", "{message}",
        "{greeting}", "{time}", "{hour}", "{minute}", "{date}", "{day}", "{day_of_month}", "{month}", "{year}",
    )

    /** Placeholders for the text caught by a pattern rule's parentheses. */
    val CAPTURE_PLACEHOLDERS = (1..Rule.MAX_CAPTURES).map { "{capture_$it}" }

    fun phoneNumber(value: String): String? {
        if (value.length > Rule.MAX_NAME_ENTRY) return null
        // Spaces, punctuation, no-break space and invisible direction marks (LRM, RLM, LRE, PDF) that chat apps insert.
        val compact = value.filterNot { it in " -.()\u00A0\u200E\u200F\u202A\u202C" }
        if (!compact.startsWith('+') || compact.length !in 3..16) return null
        val digits = compact.drop(1).map { it.digitToIntOrNull() ?: return null }
        if (digits.firstOrNull() == 0) return null
        return digits.joinToString(separator = "", prefix = "+")
    }

    fun keywords(trigger: String): List<String> =
        trigger.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun problems(rule: Rule): List<RuleProblem> = buildList {
        if (rule.kind == TriggerKind.TEXT) {
            when {
                rule.trigger.length > Rule.MAX_TRIGGER -> add(RuleProblem.TRIGGER_INVALID)

                rule.matchType == MatchType.REGEX && rule.trigger.isBlank() -> add(RuleProblem.TRIGGER_REQUIRED)

                rule.matchType == MatchType.REGEX && evaluate(rule.trigger, "") == MatchResult.INVALID ->
                    add(RuleProblem.TRIGGER_INVALID)

                rule.matchType != MatchType.REGEX && keywords(rule.trigger).isEmpty() ->
                    add(RuleProblem.TRIGGER_REQUIRED)
            }
        }
        if (!rule.silent && (rule.replies.none { it.isNotBlank() } || rule.replies.any { it.length > Rule.MAX_REPLY })) {
            add(RuleProblem.REPLY_REQUIRED)
        }
        if ((rule.only + rule.ignore).any { it.trimStart().startsWith('+') && '*' !in it && phoneNumber(it) == null }) {
            add(RuleProblem.NAME_INVALID)
        }
        if (rule.schedule != null && times(rule).any { it.days.isEmpty() }) add(RuleProblem.DAYS_REQUIRED)
    }

    fun evaluate(pattern: String, message: String): MatchResult {
        if (pattern.isBlank() || pattern.length > Rule.MAX_TRIGGER) return MatchResult.INVALID
        return try {
            val regex = Pattern.compile(pattern)
            if (message.length > Rule.MAX_MESSAGE) return MatchResult.NO_MATCH
            if (bounded(message, false) { regex.matcher(it).find() }) MatchResult.MATCH else MatchResult.NO_MATCH
        } catch (_: PatternSyntaxException) {
            MatchResult.INVALID
        }
    }

    /**
     * Runs a user pattern against [input] with a work budget. A pattern such as `(a+)+$` can take
     * longer than the age of the universe on a long message, and `(a|b)*` can overflow the stack;
     * either would freeze the editor's live test or stop the reply service. Both count as no match.
     */
    internal fun <T> bounded(input: String, fallback: T, block: (CharSequence) -> T): T = try {
        block(BudgetedText(input, intArrayOf(REGEX_BUDGET)))
    } catch (_: RegexBudgetExceeded) {
        fallback
    } catch (_: StackOverflowError) {
        fallback
    }

    /**
     * Character reads a pattern may make. Even `.*x` failing on every start of a 2,048-character
     * message needs about two million, so real patterns fit; a runaway one stops within tens of ms.
     */
    internal const val REGEX_BUDGET = 4_000_000

    private class RegexBudgetExceeded : RuntimeException(null, null, false, false)

    /** Counts every character the regex engine reads; the shared counter spans sub-sequences too. */
    private class BudgetedText(private val text: String, private val left: IntArray) : CharSequence {
        override val length: Int get() = text.length
        override fun get(index: Int): Char {
            if (--left[0] < 0) throw RegexBudgetExceeded()
            return text[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = BudgetedText(text.substring(startIndex, endIndex), left)
        override fun toString(): String = text
    }

    /** Lower case, no accents, single spaces: capitals, accents and spacing don't matter. */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase(Locale.ROOT)
            .trim()
            .replace(WHITESPACE, " ")

    fun matchesText(rule: Rule, body: String): MatchResult {
        if (body.length > Rule.MAX_MESSAGE) return MatchResult.NO_MATCH
        if (rule.kind != TriggerKind.TEXT) return MatchResult.MATCH
        if (rule.matchType == MatchType.REGEX) return evaluate(rule.trigger, body)
        val words = keywords(rule.trigger).map(::normalize).filter { it.isNotEmpty() }
        if (words.isEmpty()) return MatchResult.INVALID
        val text = normalize(body)
        val hit = words.any { word ->
            when (rule.matchType) {
                MatchType.EXACT -> text == word
                MatchType.STARTS_WITH -> text.startsWith(word)
                MatchType.ENDS_WITH -> text.endsWith(word)
                MatchType.WILDCARD -> wildcard(word, text)
                MatchType.SIMILAR -> similarity(word, text) >= rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY)
                MatchType.CONTAINS, MatchType.REGEX -> text.contains(word)
            }
        }
        return if (hit) MatchResult.MATCH else MatchResult.NO_MATCH
    }

    /**
     * For a "similar" rule, how close [body] comes to its nearest keyword (0 to 100), so the
     * editor can show why a test message did or didn't match. Null for every other rule.
     */
    fun closestSimilarity(rule: Rule, body: String): Int? {
        if (rule.kind != TriggerKind.TEXT || rule.matchType != MatchType.SIMILAR || body.length > Rule.MAX_MESSAGE) return null
        val text = normalize(body)
        return keywords(rule.trigger).map(::normalize).filter { it.isNotEmpty() }.maxOfOrNull { similarity(it, text) }
    }

    /** Whether [text] fits [pattern] as a whole, where each * stands for any text, even none. */
    internal fun wildcard(pattern: String, text: String): Boolean {
        val parts = pattern.split('*')
        if (parts.size == 1) return text == pattern
        if (!text.startsWith(parts.first())) return false
        var from = parts.first().length
        for (part in parts.subList(1, parts.size - 1)) {
            val at = text.indexOf(part, from)
            if (at < 0) return false
            from = at + part.length
        }
        val last = parts.last()
        return text.length - last.length >= from && text.endsWith(last)
    }

    /**
     * How alike two texts are, from 0 to 100: 100 minus the share of single-letter edits
     * (Levenshtein distance) needed to turn one into the other.
     */
    internal fun similarity(a: String, b: String): Int {
        val longest = maxOf(a.length, b.length)
        if (longest == 0) return 100
        // Each extra letter costs one edit, so very different lengths can skip the full count.
        if (minOf(a.length, b.length) * 2 < longest) return 100 * minOf(a.length, b.length) / longest
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return 100 - (100 * previous[b.length] + longest - 1) / longest
    }

    /** Text caught by the parentheses of a pattern rule, for {capture_1} to {capture_9}. */
    fun captures(rule: Rule, body: String): List<String> {
        if (rule.kind != TriggerKind.TEXT || rule.matchType != MatchType.REGEX || body.length > Rule.MAX_MESSAGE) return emptyList()
        return try {
            val pattern = Pattern.compile(rule.trigger)
            bounded(body, emptyList()) { text ->
                val matcher = pattern.matcher(text)
                if (!matcher.find()) {
                    emptyList()
                } else {
                    (1..minOf(matcher.groupCount(), Rule.MAX_CAPTURES)).map { matcher.group(it).orEmpty() }
                }
            }
        } catch (_: PatternSyntaxException) {
            emptyList()
        }
    }

    /** Every time window of a rule that has set times: the first one and the extra ones. */
    fun times(rule: Rule): List<Schedule> = listOfNotNull(rule.schedule) + if (rule.schedule == null) emptyList() else rule.moreTimes

    /** Whether [now] falls in any of the rule's time windows, or the rule has none. */
    fun inSchedule(rule: Rule, now: LocalDateTime): Boolean =
        rule.schedule == null || times(rule).any { inSchedule(it, now) }

    fun inSchedule(schedule: Schedule?, now: LocalDateTime): Boolean {
        if (schedule == null) return true
        val day = now.dayOfWeek.value
        val minute = now.hour * 60 + now.minute
        val previous = if (day == 1) 7 else day - 1
        return when {
            schedule.start == schedule.end -> day in schedule.days

            schedule.start < schedule.end -> day in schedule.days && minute in schedule.start until schedule.end

            // The window crosses midnight and belongs to the day it started on.
            else -> (day in schedule.days && minute >= schedule.start) ||
                (previous in schedule.days && minute < schedule.end)
        }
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
        val name = normalize(entry)

        // "Tim*" names everyone whose name starts with Tim; "+972*" every number from that country.
        fun same(value: String?): Boolean =
            if ('*' in name) wildcard(name, normalize(value.orEmpty())) else name == normalize(value.orEmpty())
        when {
            number != null -> number in chat.numbers

            name.isEmpty() || name.all { it == '*' } -> false

            name.startsWith('+') && '*' in name -> {
                val digits = name.filterNot { it in " -.()" }
                chat.numbers.any { wildcard(digits, it) }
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

    private fun paused(rule: Rule, chat: Conversation, now: LocalDateTime, nowMillis: Long, history: ReplyHistory): Boolean {
        if (rule.once) return history.answeredOnce(rule.id, chat.key)
        if (rule.pauseUntil in 0 until MINUTES_PER_DAY) {
            val last = history.lastReply(rule.id, chat.key) ?: return false
            return pausedUntilTime(rule.pauseUntil, nowMillis - last, now)
        }
        if (rule.pauseMinutes <= 0) return false
        val last = history.lastReply(rule.id, chat.key) ?: return false
        return nowMillis - last in 0 until rule.pauseMinutes * 60_000L
    }

    /**
     * Whether a pause that lasts until [untilMinute] o'clock still runs, [sinceMillis] after the
     * reply that started it. The pause ends at the first such time after the reply, so a reply at
     * 20:00 with "until 9:00" stays quiet until 9:00 the next morning.
     */
    internal fun pausedUntilTime(untilMinute: Int, sinceMillis: Long, now: LocalDateTime): Boolean {
        if (sinceMillis < 0) return false
        val replied = now.minusNanos(sinceMillis * 1_000_000L)
        var end = replied.toLocalDate().atTime(untilMinute / 60, untilMinute % 60)
        if (!end.isAfter(replied)) end = end.plusDays(1)
        return now.isBefore(end)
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

    /** Whether the rule is paused until a set time. A time further away than the longest pause is ignored. */
    fun snoozed(rule: Rule, nowMillis: Long): Boolean =
        rule.snoozedUntil > nowMillis && rule.snoozedUntil - nowMillis <= Rule.MAX_SNOOZE_MS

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
        snoozed(rule, nowMillis) -> Verdict.SNOOZED
        problems(rule).isNotEmpty() -> Verdict.INVALID
        rule.kind == TriggerKind.FIRST_MESSAGE && !newChat -> Verdict.NOT_NEW_CHAT
        !inSchedule(rule, now) -> Verdict.OUTSIDE_SCHEDULE
        !phone.containsAll(rule.phone) -> Verdict.PHONE_STATE
        !appliesTo(rule, chat) -> Verdict.CHAT_NOT_ALLOWED
        paused(rule, chat, now, nowMillis, history) -> Verdict.PAUSED
        matchesText(rule, body) != MatchResult.MATCH -> Verdict.NO_TEXT_MATCH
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

    fun plan(rule: Rule, chat: Conversation, body: String, now: LocalDateTime, locale: Locale, random: Random): PlannedReply {
        val usable = rule.replies.filter { it.isNotBlank() }
        val chosen = if (rule.replyMode == ReplyMode.RANDOM && usable.isNotEmpty()) listOf(usable.random(random)) else usable
        val low = rule.delayMin.coerceIn(0, Rule.MAX_DELAY)
        val high = rule.delayMax.coerceIn(low, Rule.MAX_DELAY)
        val caught = captures(rule, body)
        return PlannedReply(rule, chosen.map { fill(it, chat, body, now, locale, caught) }, random.nextInt(low, high + 1))
    }

    /**
     * The wait before each reply after the first, in milliseconds. A rule with a delay waits its own
     * random time before every reply, not just the first; one without a delay sends them [BETWEEN_REPLIES_MS] apart.
     */
    fun gaps(rule: Rule, count: Int, random: Random): List<Long> {
        val low = rule.delayMin.coerceIn(0, Rule.MAX_DELAY)
        val high = rule.delayMax.coerceIn(low, Rule.MAX_DELAY)
        return List(count.coerceIn(0, Rule.MAX_REPLIES)) {
            if (high == 0) BETWEEN_REPLIES_MS else maxOf(BETWEEN_REPLIES_MS, random.nextInt(low, high + 1) * 1000L)
        }
    }

    const val BETWEEN_REPLIES_MS = 1_500L

    /** What is left of a [delayMillis] wait after [spentMillis] already went by, for example on a server's answer. */
    fun remainingDelay(delayMillis: Long, spentMillis: Long): Long =
        (delayMillis - spentMillis.coerceAtLeast(0L)).coerceAtLeast(0L)

    fun fill(
        template: String,
        chat: Conversation,
        message: String,
        now: LocalDateTime,
        locale: Locale,
        captures: List<String> = emptyList(),
    ): String {
        val name = chat.sender?.trim().orEmpty()
        val values = mapOf(
            "{name}" to name,
            "{first_name}" to name.substringBefore(' '),
            "{last_name}" to name.substringAfter(' ', "").trim().substringAfterLast(' '),
            "{group}" to chat.title?.trim().orEmpty(),
            "{message}" to message.trim(),
            "{greeting}" to Greeting.forHour(now.hour, locale),
            "{time}" to now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)),
            "{hour}" to now.format(DateTimeFormatter.ofPattern("HH", locale)),
            "{minute}" to now.format(DateTimeFormatter.ofPattern("mm", locale)),
            "{date}" to now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
            "{day}" to now.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
            "{day_of_month}" to now.format(DateTimeFormatter.ofPattern("d", locale)),
            "{month}" to now.month.getDisplayName(TextStyle.FULL_STANDALONE, locale),
            "{year}" to now.format(DateTimeFormatter.ofPattern("yyyy", locale)),
        ) + CAPTURE_PLACEHOLDERS.mapIndexed { index, token -> token to captures.getOrElse(index) { "" } }
        // One pass, so text inserted by a placeholder is never expanded again.
        val out = StringBuilder()
        var index = 0
        while (index < template.length && out.length < MAX_FILLED) {
            val key = values.keys.firstOrNull { template.startsWith(it, index) }
            if (key != null) {
                val value = values.getValue(key)
                out.append(value, 0, minOf(value.length, MAX_FILLED - out.length))
                index += key.length
            } else {
                out.append(template[index])
                index++
            }
        }
        // Avoid cutting an emoji in the middle of its surrogate pair.
        if (out.lastOrNull()?.isHighSurrogate() == true) out.setLength(out.length - 1)
        return out.toString()
    }

    private const val MINUTES_PER_DAY = 24 * 60
    private const val MAX_FILLED = Rule.MAX_REPLY + Rule.MAX_MESSAGE
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val WHITESPACE = Regex("\\s+")
}
