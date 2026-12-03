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
}
