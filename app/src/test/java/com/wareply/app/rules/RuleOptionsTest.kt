// Covers the rule options added for AutoResponder parity: extra time windows, pausing until a
// time of day, phone states, per-rule chat apps, "go to" follow-ups, chance, and their cleanup on load.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import kotlin.random.Random

class RuleOptionsTest {
    private class FakeHistory(
        val last: Map<String, Long> = emptyMap(),
        val turn: Map<String, Pair<String, Long>> = emptyMap(),
    ) : ReplyHistory {
        override fun isNewChat(chatKey: String) = true
        override fun lastReply(ruleId: String, chatKey: String) = last["$ruleId|$chatKey"]
        override fun lastRule(chatKey: String) = turn[chatKey]
    }

    private val dana = Conversation(group = false, title = null, sender = "Dana", number = "+12025550100", app = "WHATSAPP")
    private val monday10 = LocalDateTime.of(2026, 11, 30, 10, 0)
    private val now = 10_000_000_000L

    private fun rule(id: String = "r", build: Rule.() -> Rule = { this }) =
        Rule(id = id, kind = TriggerKind.ANY, replies = listOf("Hi")).build()

    private fun verdict(rule: Rule, at: LocalDateTime = monday10, history: ReplyHistory = FakeHistory(), phone: Set<PhoneState> = emptySet()) =
        RuleEngine.verdict(rule, dana, "hello", at, now, history, phone = phone)

    @Test fun anyExtraTimeWindowLetsTheRuleAnswer() {
        val morning = Schedule(days = setOf(1), start = 8 * 60, end = 9 * 60)
        val evening = Schedule(days = setOf(1), start = 18 * 60, end = 20 * 60)
        val two = rule { copy(schedule = morning, moreTimes = listOf(evening)) }
        assertEquals(Verdict.OUTSIDE_SCHEDULE, verdict(two))
        assertEquals(Verdict.MATCH, verdict(two, monday10.withHour(19)))
        assertEquals(Verdict.MATCH, verdict(two, monday10.withHour(8)))
        // Extra windows mean nothing while the rule answers always.
        assertEquals(Verdict.MATCH, verdict(rule { copy(moreTimes = listOf(morning)) }))
    }

    @Test fun anEmptyExtraWindowNeedsDays() {
        val bad = rule { copy(schedule = Schedule(), moreTimes = listOf(Schedule(days = emptySet()))) }
        assertTrue(RuleProblem.DAYS_REQUIRED in RuleEngine.problems(bad))
    }

    @Test fun pauseUntilATimeEndsAtTheNextSuchTime() {
        // Replied at 20:00, quiet until 9:00 the next morning.
        assertTrue(RuleEngine.pausedUntilTime(9 * 60, 13 * HOUR, LocalDateTime.of(2026, 12, 1, 8, 59)))
        assertFalse(RuleEngine.pausedUntilTime(9 * 60, 13 * HOUR, LocalDateTime.of(2026, 12, 1, 9, 0)))
        // Replied at 7:00, quiet until 9:00 the same day.
        assertTrue(RuleEngine.pausedUntilTime(9 * 60, 1 * HOUR, LocalDateTime.of(2026, 12, 1, 8, 0)))
        assertFalse(RuleEngine.pausedUntilTime(9 * 60, 2 * HOUR, LocalDateTime.of(2026, 12, 1, 9, 0)))
        // A reply in the future (clock changed) never pauses.
        assertFalse(RuleEngine.pausedUntilTime(9 * 60, -HOUR, monday10))
    }

    @Test fun pauseUntilATimeAppliesPerChat() {
        val quiet = rule { copy(pauseUntil = 12 * 60) }
        val repliedAt9 = FakeHistory(last = mapOf("r|${dana.key}" to now - HOUR))
        assertEquals(Verdict.PAUSED, verdict(quiet, history = repliedAt9))
        assertEquals(Verdict.MATCH, verdict(quiet))
    }

    @Test fun phoneStatesMustAllHold() {
        val both = rule { copy(phone = setOf(PhoneState.LOCKED, PhoneState.CHARGING)) }
        assertEquals(Verdict.PHONE_STATE, verdict(both))
        assertEquals(Verdict.PHONE_STATE, verdict(both, phone = setOf(PhoneState.LOCKED)))
        assertEquals(Verdict.MATCH, verdict(both, phone = setOf(PhoneState.LOCKED, PhoneState.CHARGING, PhoneState.SILENT)))
        assertEquals(Verdict.MATCH, verdict(rule(), phone = emptySet()))
    }

    @Test fun aRuleCanBeLimitedToOneChatApp() {
        val business = rule { copy(apps = setOf("BUSINESS")) }
        assertEquals(Verdict.CHAT_NOT_ALLOWED, verdict(business))
        assertEquals(Verdict.MATCH, RuleEngine.verdict(business, dana.copy(app = "BUSINESS"), "hello", monday10, now, FakeHistory()))
        // A message whose app is unknown, like the fake test chat, is not held back.
        assertEquals(Verdict.MATCH, RuleEngine.verdict(business, dana.copy(app = null), "hello", monday10, now, FakeHistory()))
    }

    @Test fun goToHandsTheChatToAnotherRulesFollowUps() {
        val menu = rule("menu")
        val option = Rule(id = "one", parentId = "menu", trigger = "1", matchType = MatchType.EXACT, replies = listOf("One"))
        val back = rule("back") { copy(goTo = "menu") }
        val afterBack = FakeHistory(turn = mapOf(dana.key to ("back" to now - 1_000L)))
        assertEquals(listOf(option), RuleEngine.activeFollowUps(listOf(menu, option, back), dana.key, now, afterBack))
        // A link to a rule that is gone falls back to the rule's own follow-ups (none).
        val dangling = back.copy(goTo = "missing")
        assertTrue(RuleEngine.activeFollowUps(listOf(menu, option, dangling), dana.key, now, afterBack).isEmpty())
    }

    @Test fun chanceSkipsToTheNextRule() {
        val rare = rule("rare") { copy(chance = 30) }
        val fallback = rule("fallback")
        val history = FakeHistory()
        val never = object : Random() {
            override fun nextBits(bitCount: Int) = 0
            override fun nextInt(until: Int) = until - 1
        }
        val always = object : Random() {
            override fun nextBits(bitCount: Int) = 0
            override fun nextInt(until: Int) = 0
        }
        assertEquals("fallback", RuleEngine.select(listOf(rare, fallback), dana, "hi", monday10, now, history, random = never)?.id)
        assertEquals("rare", RuleEngine.select(listOf(rare, fallback), dana, "hi", monday10, now, history, random = always)?.id)
        val (picked, closest) = RuleEngine.decide(listOf(rare), dana, "hi", monday10, now, history, random = never)
        assertNull(picked)
        assertEquals(Verdict.SKIPPED_BY_CHANCE, closest)
        assertTrue((1..200).all { RuleEngine.picked(rule(), Random(it)) })
    }

    @Test fun storedValuesAreCleaned() {
        val messy = rule {
            copy(
                chance = 0, pauseUntil = 99_999, label = "x".repeat(80) + "\u0007",
                apps = setOf("WHATSAPP", "com.evil"), goTo = "r",
                schedule = Schedule(), moreTimes = List(12) { Schedule(days = setOf(9, 1), start = -5, end = 9_999) },
            )
        }
        val clean = RuleStore.sanitize(messy)
        assertEquals(Rule.MIN_CHANCE, clean.chance)
        assertEquals(-1, clean.pauseUntil)
        assertEquals(Rule.MAX_LABEL, clean.label.length)
        assertEquals(setOf("WHATSAPP"), clean.apps)
        assertNull(clean.goTo)
        assertEquals(Rule.MAX_TIMES - 1, clean.moreTimes.size)
        assertEquals(setOf(1), clean.moreTimes.first().days)
        assertEquals(0, clean.moreTimes.first().start)
    }

    @Test fun goToLinksSurviveStorageAndBackupMerge() {
        val menu = rule("menu")
        val back = rule("back") { copy(goTo = "menu") }
        val orphan = rule("orphan") { copy(goTo = "missing") }
        val stored = RuleStore.decode(RuleStore.encode(listOf(menu, back, orphan)))
        assertEquals("menu", stored.first { it.id == "back" }.goTo)
        assertNull(stored.first { it.id == "orphan" }.goTo)

        var next = 0
        val merged = Backup.merge(emptyList(), listOf(menu, back)) { "new${next++}" }!!
        assertEquals(merged.first().id, merged.last().goTo)
        val restored = Backup.read(Backup.export(listOf(menu, back, orphan)))!!
        assertEquals("menu", restored.first { it.id == "back" }.goTo)
        assertNull(restored.first { it.id == "orphan" }.goTo)
    }

    private companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
