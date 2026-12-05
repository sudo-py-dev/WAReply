// Exercises the per-rule verdicts that explain why a message got no reply, without Android.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ExplainTest {
    private val direct = Conversation(group = false, title = null, sender = "Dana Levi", number = "+12025550100")
    private val team = Conversation(group = true, title = "Team", sender = "Omar", number = null)
    private val monday = LocalDateTime.of(2026, 11, 30, 10, 0)
    private val now = 1_000_000L

    private class FakeHistory(
        val seen: Set<String> = emptySet(),
        val last: Map<String, Long> = emptyMap(),
        val turn: Map<String, Pair<String, Long>> = emptyMap(),
    ) : ReplyHistory {
        override fun isNewChat(chatKey: String) = chatKey !in seen
        override fun lastReply(ruleId: String, chatKey: String) = last["$ruleId|$chatKey"]
        override fun lastRule(chatKey: String) = turn[chatKey]
    }

    private fun rule(
        id: String = "r",
        trigger: String = "hours",
        vararg replies: String = arrayOf("We open at 9"),
        build: Rule.() -> Rule = {
            this
        },
    ) =
        Rule(id = id, trigger = trigger, replies = replies.toList()).build()

    private fun verdict(rule: Rule, chat: Conversation = direct, body: String = "hours", history: ReplyHistory = FakeHistory()) =
        RuleEngine.verdict(rule, chat, body, monday, now, history)

    @Test fun aMatchingRuleSaysMatch() {
        assertEquals(Verdict.MATCH, verdict(rule()))
    }

    @Test fun eachCheckHasItsOwnVerdict() {
        assertEquals(Verdict.DISABLED, verdict(rule { copy(enabled = false) }))
        assertEquals(Verdict.INVALID, verdict(rule(trigger = "")))
        assertEquals(Verdict.INVALID, verdict(rule { copy(replies = listOf("")) }))
        assertEquals(
            Verdict.NOT_NEW_CHAT,
            verdict(rule { copy(kind = TriggerKind.FIRST_MESSAGE) }, history = FakeHistory(seen = setOf(direct.key))),
        )
        // Monday 10:00 is outside a Tuesday-only schedule.
        assertEquals(Verdict.OUTSIDE_SCHEDULE, verdict(rule { copy(schedule = Schedule(days = setOf(2), start = 0, end = 0)) }))
        assertEquals(Verdict.CHAT_NOT_ALLOWED, verdict(rule(), chat = team))
        assertEquals(Verdict.CHAT_NOT_ALLOWED, verdict(rule { copy(ignore = listOf("Dana Levi")) }))
        assertEquals(
            Verdict.PAUSED,
            verdict(rule { copy(pauseMinutes = 10) }, history = FakeHistory(last = mapOf("r|${direct.key}" to now - 60_000L))),
        )
        assertEquals(Verdict.NO_TEXT_MATCH, verdict(rule(), body = "hello"))
    }

    @Test fun anAnyRuleNeverFailsTheTextCheck() {
        assertEquals(Verdict.MATCH, verdict(rule(trigger = "") { copy(kind = TriggerKind.ANY) }, body = "anything"))
    }

    @Test fun checksRunInTheOrderOfTheEnum() {
        // Disabled beats every later problem.
        val broken = rule(trigger = "") { copy(enabled = false, chats = ChatScope.GROUPS) }
        assertEquals(Verdict.DISABLED, verdict(broken))
        // A rule for groups reports the chat before it looks at the text.
        assertEquals(Verdict.CHAT_NOT_ALLOWED, verdict(rule { copy(chats = ChatScope.GROUPS) }, body = "hello"))
        val order = Verdict.entries.map { it.name }
        assertEquals(
            listOf(
                "DISABLED", "SNOOZED", "INVALID", "NOT_NEW_CHAT", "OUTSIDE_SCHEDULE", "PHONE_STATE", "CHAT_NOT_ALLOWED", "PAUSED",
                "NO_TEXT_MATCH", "SKIPPED_BY_CHANCE", "MATCH",
            ),
            order,
        )
    }

    @Test fun selectAgreesWithExplainForManyCases() {
        val rules = listOf(
            rule("a", "price") { copy(enabled = false) },
            rule("b", "hours") { copy(chats = ChatScope.GROUPS) },
            rule("c", "hours") { copy(schedule = Schedule(days = setOf(3), start = 0, end = 0)) },
            rule("d", "hours"),
            rule("e", "hours"),
        )
        for (chat in listOf(direct, team)) {
            for (body in listOf("hours", "price", "hello", "")) {
                val history = FakeHistory()
                val (picked, closest) = RuleEngine.decide(rules, chat, body, monday, now, history)
                val explained = RuleEngine.explain(rules, chat, body, monday, now, history)
                val firstMatch = explained.firstOrNull { it.second == Verdict.MATCH }?.first
                assertEquals("chat=${chat.key} body=$body", picked?.id, firstMatch?.id)
                assertEquals(RuleEngine.closest(explained.map { it.second }), closest)
            }
        }
    }

    @Test fun explainListsFollowUpsBeforeTopLevelRules() {
        val menu = rule("menu", "menu")
        val one = rule("one", "1") { copy(parentId = "menu") }
        val history = FakeHistory(turn = mapOf(direct.key to ("menu" to now - 1_000L)))
        val ids = RuleEngine.explain(listOf(menu, one), direct, "1", monday, now, history).map { it.first.id }
        assertEquals(listOf("one", "menu"), ids)
    }

    @Test fun explainIsEmptyWithoutRules() {
        assertTrue(RuleEngine.explain(emptyList(), direct, "hi", monday, now, FakeHistory()).isEmpty())
    }

    @Test fun closestPicksTheCheckThatGotFurthest() {
        assertNull(RuleEngine.closest(emptyList()))
        assertNull(RuleEngine.closest(listOf(Verdict.DISABLED, Verdict.MATCH)))
        assertEquals(Verdict.DISABLED, RuleEngine.closest(listOf(Verdict.DISABLED)))
        assertEquals(
            Verdict.NO_TEXT_MATCH,
            RuleEngine.closest(listOf(Verdict.DISABLED, Verdict.CHAT_NOT_ALLOWED, Verdict.NO_TEXT_MATCH, Verdict.PAUSED)),
        )
        assertEquals(Verdict.PAUSED, RuleEngine.closest(listOf(Verdict.OUTSIDE_SCHEDULE, Verdict.PAUSED)))
    }
}
