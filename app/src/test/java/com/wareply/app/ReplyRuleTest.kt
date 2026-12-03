// Exercises matching, validation and the bounds applied to notification text.
package com.wareply.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReplyRuleTest {
    @Test fun findsPatternWithinMessage() {
        assertEquals(MatchResult.MATCH, ReplyRule.evaluate("(?i)\\bhours\\b", "What are your HOURS?"))
        assertEquals(MatchResult.NO_MATCH, ReplyRule.evaluate("\\bhours\\b", "hourglass"))
    }

    @Test fun rejectsInvalidOrUnsupportedPatterns() {
        assertEquals(MatchResult.INVALID, ReplyRule.evaluate("[", "message"))
        assertEquals(MatchResult.INVALID, ReplyRule.evaluate("(?<=a)b", "ab"))
        assertEquals(MatchResult.INVALID, ReplyRule.evaluate("a".repeat(257), "a"))
    }

    @Test fun skipsOversizedMessagesAndReplies() {
        assertEquals(MatchResult.NO_MATCH, ReplyRule.evaluate("a", "a".repeat(2049)))
        assertFalse(ReplyRule.validReply("a".repeat(1001)))
        assertFalse(ReplyRule.validReply(" "))
    }

    @Test fun handlesNestedRepetition() {
        assertEquals(MatchResult.NO_MATCH, ReplyRule.evaluate("^(a+)+$", "a".repeat(2047) + "!"))
    }

    @Test fun appliesNumberRulesBeforeDirectRules() {
        val direct = SavedRule("hours", "General hours")
        val number = SavedRule("hours", "Private hours", Audience.NUMBER, "+12025550100")
        val rules = listOf(direct, number)
        val chat = Conversation(false, null, ReplyRule.phoneNumber("+1 (202) 555-0100"))

        assertEquals(number, ReplyRule.select(rules, chat, "hours"))
        assertEquals(direct, ReplyRule.select(rules, chat.copy(number = null), "hours"))
        assertEquals(direct, ReplyRule.select(listOf(number.copy(pattern = "fees"), direct), chat, "hours"))
    }

    @Test fun keepsGroupAndDirectRulesSeparate() {
        val direct = SavedRule("hours", "General hours")
        val group = SavedRule("hours", "Team hours", Audience.GROUP, "Team")
        val chat = Conversation(true, "Team", null)

        assertEquals(group, ReplyRule.select(listOf(direct, group), chat, "hours"))
        assertEquals(null, ReplyRule.select(listOf(direct, group), chat.copy(title = "team"), "hours"))
        assertEquals(null, ReplyRule.select(listOf(group), chat.copy(group = false), "hours"))
        assertEquals(null, ReplyRule.select(listOf(direct, group), chat.copy(title = null), "hours"))
    }

    @Test fun acceptsOnlyInternationalPhoneNumbers() {
        assertEquals("+12025550100", ReplyRule.phoneNumber("+1 (202) 555-0100"))
        assertEquals("+12025550100", ReplyRule.phoneNumber("+١ (٢٠٢) ٥٥٥-٠١٠٠"))
        assertEquals(null, ReplyRule.phoneNumber("2025550100"))
        assertEquals(null, ReplyRule.phoneNumber("+02025550100"))
        assertEquals(null, ReplyRule.phoneNumber("+12025550100;ext=1"))
    }
}
