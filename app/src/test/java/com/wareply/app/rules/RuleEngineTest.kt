// Exercises rule matching, chat filters, timing and reply text, without Android.
package com.wareply.app.rules

import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    private val direct = Conversation(group = false, title = null, sender = "Dana Levi", number = "+12025550100")
    private val unknown = Conversation(group = false, title = null, sender = "+1 202-555-0199", number = null)
    private val team = Conversation(group = true, title = "Team", sender = "Omar", number = null)
    private val monday = LocalDateTime.of(2026, 11, 30, 10, 0)

    private class FakeHistory(val seen: Set<String> = emptySet(), val last: Map<String, Long> = emptyMap()) : ReplyHistory {
        override fun isNewChat(chatKey: String) = chatKey !in seen
        override fun lastReply(ruleId: String, chatKey: String) = last["$ruleId|$chatKey"]
    }

    private fun rule(trigger: String = "hours", vararg replies: String = arrayOf("We open at 9")) =
        Rule(id = trigger, trigger = trigger, replies = replies.toList())

    private fun select(rules: List<Rule>, chat: Conversation = direct, body: String = "hours", history: ReplyHistory = FakeHistory()) =
        RuleEngine.select(rules, chat, body, monday, 1_000_000L, history)

    @Test fun keywordMatchingIgnoresCaseAccentsAndSpacing() {
        val contains = rule("price, cost")
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(contains, "What's the PRICE?"))
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(contains, "cost please"))
        assertEquals(MatchResult.NO_MATCH, RuleEngine.matchesText(contains, "hello"))

        val exact = rule("Café  open").copy(matchType = MatchType.EXACT)
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(exact, "  cafe open "))
        assertEquals(MatchResult.NO_MATCH, RuleEngine.matchesText(exact, "is the cafe open"))

        val starts = rule("hi").copy(matchType = MatchType.STARTS_WITH)
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(starts, "Hi there"))
        assertEquals(MatchResult.NO_MATCH, RuleEngine.matchesText(starts, "oh hi"))
    }

    @Test fun hebrewAndArabicMarksDoNotMatter() {
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(rule("שלום"), "שָׁלוֹם לכולם"))
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(rule("مرحبا"), "مَرْحَبًا"))
    }

    @Test fun regexUsesLinearTimeEngineAndRejectsBadPatterns() {
        val regex = rule("(?i)\\bhours\\b").copy(matchType = MatchType.REGEX)
        assertEquals(MatchResult.MATCH, RuleEngine.matchesText(regex, "What are your HOURS?"))
        assertEquals(MatchResult.INVALID, RuleEngine.evaluate("[", "x"))
        assertEquals(MatchResult.INVALID, RuleEngine.evaluate("(?<=a)b", "ab"))
        assertEquals(MatchResult.NO_MATCH, RuleEngine.evaluate("^(a+)+$", "a".repeat(2047) + "!"))
        assertEquals(MatchResult.NO_MATCH, RuleEngine.matchesText(regex, "hours".repeat(500)))
    }

    @Test fun reportsProblemsBeforeSaving() {
        assertEquals(listOf(RuleProblem.TRIGGER_REQUIRED), RuleEngine.problems(rule(" , ")))
        assertEquals(listOf(RuleProblem.TRIGGER_INVALID), RuleEngine.problems(rule("[").copy(matchType = MatchType.REGEX)))
        assertEquals(listOf(RuleProblem.REPLY_REQUIRED), RuleEngine.problems(rule("hi", " ")))
        assertEquals(listOf(RuleProblem.NAME_INVALID), RuleEngine.problems(rule().copy(only = listOf("+0123"))))
        assertEquals(listOf(RuleProblem.DAYS_REQUIRED), RuleEngine.problems(rule().copy(schedule = Schedule(days = emptySet()))))
        assertTrue(RuleEngine.problems(rule("").copy(kind = TriggerKind.ANY)).isEmpty())
    }

    @Test fun firstMatchingRuleInOrderWins() {
        val first = rule("hours", "First")
        val second = rule("hours", "Second").copy(id = "b")
        assertEquals(first, select(listOf(first, second)))
        assertEquals(second, select(listOf(first.copy(enabled = false), second)))
    }

    @Test fun chatScopeAndContactFilters() {
        val groupsOnly = rule().copy(chats = ChatScope.GROUPS)
        assertNull(select(listOf(groupsOnly)))
        assertEquals(groupsOnly, select(listOf(groupsOnly), team))
        assertNull(select(listOf(rule()), team))

        val saved = rule().copy(contacts = ContactFilter.SAVED)
        val strangers = rule().copy(contacts = ContactFilter.UNKNOWN)
        assertEquals(saved, select(listOf(saved, strangers)))
        assertEquals(strangers, select(listOf(saved, strangers), unknown))
    }

    @Test fun onlyAndIgnoreListsByNameGroupOrNumber() {
        val onlyDana = rule().copy(only = listOf("dana levi"))
        assertEquals(onlyDana, select(listOf(onlyDana)))
        assertNull(select(listOf(onlyDana), unknown))

        val byNumber = rule().copy(only = listOf("+1 (202) 555-0100"))
        assertEquals(byNumber, select(listOf(byNumber)))

        val ignored = rule().copy(chats = ChatScope.ALL, only = listOf("Team"), ignore = listOf("team"))
        assertNull(select(listOf(ignored), team))
    }

    @Test fun scheduleIncludingOvernightWindows() {
        val office = Schedule(days = setOf(1, 2, 3, 4, 5), start = 9 * 60, end = 17 * 60)
        assertTrue(RuleEngine.inSchedule(office, monday))
        assertFalse(RuleEngine.inSchedule(office, monday.withHour(18)))
        assertFalse(RuleEngine.inSchedule(office, monday.plusDays(5)))

        val night = Schedule(days = setOf(1), start = 22 * 60, end = 6 * 60)
        assertTrue(RuleEngine.inSchedule(night, monday.withHour(23)))
        assertTrue(RuleEngine.inSchedule(night, monday.plusDays(1).withHour(5)))
        assertFalse(RuleEngine.inSchedule(night, monday.withHour(5)))

        assertTrue(RuleEngine.inSchedule(Schedule(days = setOf(1), start = 0, end = 0), monday))
    }

    @Test fun pauseAndFirstMessage() {
        val paused = rule().copy(pauseMinutes = 60)
        val recent = FakeHistory(last = mapOf("hours|${direct.key}" to 1_000_000L - 59 * 60_000L))
        val old = FakeHistory(last = mapOf("hours|${direct.key}" to 1_000_000L - 61 * 60_000L))
        assertNull(select(listOf(paused), history = recent))
        assertEquals(paused, select(listOf(paused), history = old))

        val welcome = rule("").copy(kind = TriggerKind.FIRST_MESSAGE)
        assertEquals(welcome, select(listOf(welcome), body = "anything"))
        assertNull(select(listOf(welcome), body = "anything", history = FakeHistory(seen = setOf(direct.key))))
    }

    @Test fun placeholdersFillOnceAndRepliesFollowMode() {
        val text = RuleEngine.fill("Hi {first_name}, got \"{message}\" on {day}", direct, " {name} ", monday, Locale.US)
        assertEquals("Hi Dana, got \"{name}\" on Monday", text)
        assertEquals("Team", RuleEngine.fill("{group}", team, "", monday, Locale.US))

        val many = rule("hours", "A", " ", "B").copy(delayMin = 5, delayMax = 5)
        val all = RuleEngine.plan(many, direct, "hours", monday, Locale.US, Random(1))
        assertEquals(listOf("A", "B"), all.texts)
        assertEquals(5, all.delaySeconds)
        val one = RuleEngine.plan(many.copy(replyMode = ReplyMode.RANDOM), direct, "hours", monday, Locale.US, Random(1))
        assertEquals(1, one.texts.size)
    }

    @Test fun acceptsOnlyInternationalPhoneNumbers() {
        assertEquals("+12025550100", RuleEngine.phoneNumber("+1 (202) 555-0100"))
        assertEquals("+12025550100", RuleEngine.phoneNumber("+١ (٢٠٢) ٥٥٥-٠١٠٠"))
        assertNull(RuleEngine.phoneNumber("2025550100"))
        assertNull(RuleEngine.phoneNumber("+02025550100"))
        assertNull(RuleEngine.phoneNumber("+12025550100;ext=1"))
    }

    @Test fun storeDropsMalformedDataAndClampsValues() {
        assertTrue(RuleStore.decode("not json").isEmpty())
        val decoded = RuleStore.decode("""[{"id":"a","delayMin":900,"delayMax":1,"replies":[],"extra":1},{"id":"a"}]""")
        assertEquals(1, decoded.size)
        assertEquals(Rule.MAX_DELAY, decoded[0].delayMin)
        assertEquals(Rule.MAX_DELAY, decoded[0].delayMax)
        assertEquals(listOf(""), decoded[0].replies)
        val rules = listOf(rule().copy(schedule = Schedule(days = setOf(1, 9))))
        assertEquals(setOf(1), RuleStore.decode(RuleStore.encode(rules))[0].schedule?.days)
    }
}
