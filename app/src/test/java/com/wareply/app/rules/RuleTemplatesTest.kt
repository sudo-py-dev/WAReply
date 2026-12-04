// Every template must start as a valid rule that the engine and the store accept unchanged.
package com.wareply.app.rules

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleTemplatesTest {
    private fun build(template: RuleTemplate) =
        RuleTemplates.build(template, "id-${template.name}", "Name", "Reply text", "hours, open")

    private val dana = Conversation(group = false, title = null, sender = "Dana", number = "+12025550100")
    private val monday10 = LocalDateTime.of(2026, 11, 30, 10, 0)
    private val monday20 = LocalDateTime.of(2026, 11, 30, 20, 0)
    private val saturdayNoon = LocalDateTime.of(2026, 12, 5, 12, 0)
    private val tuesdayEarly = LocalDateTime.of(2026, 12, 1, 8, 0)

    private object Fresh : ReplyHistory {
        override fun isNewChat(chatKey: String) = true
        override fun lastReply(ruleId: String, chatKey: String): Long? = null
        override fun lastRule(chatKey: String): Pair<String, Long>? = null
    }

    private fun pick(rule: Rule, body: String, at: LocalDateTime) =
        RuleEngine.select(listOf(rule), dana, body, at, 1_000_000L, Fresh)

    @Test fun everyTemplateSurvivesTheStoreUnchanged() {
        RuleTemplate.entries.forEach {
            val rule = build(it)
            assertEquals(it.name, rule, RuleStore.sanitize(rule))
            assertEquals(it.name, listOf(rule), RuleStore.decode(RuleStore.encode(listOf(rule))))
            assertTrue(it.name, rule.replies.single().isNotBlank())
            assertTrue(it.name, rule.delayMax <= Rule.MAX_DELAY)
        }
    }

    @Test fun awayAnswersEverythingButNotTwiceAnHour() {
        val rule = build(RuleTemplate.AWAY)
        assertNotNull(pick(rule, "anything at all", monday10))
        assertEquals(60, rule.pauseMinutes)
    }

    @Test fun closedAnswersOnlyOutsideWorkingHours() {
        val rule = build(RuleTemplate.CLOSED)
        assertNull(pick(rule, "hello", monday10))
        assertNotNull(pick(rule, "hello", monday20))
        assertNotNull(pick(rule, "hello", tuesdayEarly))
        assertNull(pick(rule, "hello", saturdayNoon))
    }

    @Test fun welcomeIsForANewChatOnce() {
        val rule = build(RuleTemplate.WELCOME)
        assertTrue(rule.once)
        assertNotNull(pick(rule, "hi", monday10))
    }

    @Test fun questionAnswersItsKeywords() {
        val rule = build(RuleTemplate.QUESTION)
        assertNotNull(pick(rule, "What are your opening hours?", monday10))
        assertNull(pick(rule, "unrelated", monday10))
    }
}
