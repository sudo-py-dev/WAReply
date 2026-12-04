package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozeTest {
    private val rule = Rule(id = "r", trigger = "hi", replies = listOf("yo"))

    @Test fun `a rule is quiet until its time and active after`() {
        val paused = rule.copy(snoozedUntil = 10_000L)
        assertTrue(RuleEngine.snoozed(paused, 9_999L))
        assertFalse(RuleEngine.snoozed(paused, 10_000L))
        assertFalse(RuleEngine.snoozed(rule, 0L))
    }

    @Test fun `a time further away than the longest pause is ignored`() {
        val far = rule.copy(snoozedUntil = Rule.MAX_SNOOZE_MS + 2_000L)
        assertFalse(RuleEngine.snoozed(far, 1_000L))
        assertTrue(RuleEngine.snoozed(rule.copy(snoozedUntil = Rule.MAX_SNOOZE_MS + 1_000L), 1_000L))
    }

    @Test fun `a paused rule is reported as paused and does not answer`() {
        val chat = Conversation(group = false, title = null, sender = "Dan", number = null)
        val history = object : ReplyHistory {
            override fun isNewChat(chatKey: String) = true
            override fun lastReply(ruleId: String, chatKey: String): Long? = null
            override fun lastRule(chatKey: String): Pair<String, Long>? = null
        }
        val now = java.time.LocalDateTime.of(2026, 1, 5, 12, 0)
        val paused = rule.copy(snoozedUntil = 50_000L)
        assertEquals(Verdict.SNOOZED, RuleEngine.verdict(paused, chat, "hi", now, 1_000L, history))
        assertEquals(Verdict.MATCH, RuleEngine.verdict(paused, chat, "hi", now, 60_000L, history))
        assertEquals(Verdict.DISABLED, RuleEngine.verdict(paused.copy(enabled = false), chat, "hi", now, 1_000L, history))
    }

    @Test fun `the pause survives storage and a negative value is cleared`() {
        val back = RuleStore.decode(RuleStore.encode(listOf(rule.copy(snoozedUntil = 12_345L)))).single()
        assertEquals(12_345L, back.snoozedUntil)
        assertEquals(0L, RuleStore.sanitize(rule.copy(snoozedUntil = -5L)).snoozedUntil)
    }
}
