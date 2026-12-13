// Rules, lists and messages with extreme numbers, control characters and broken unicode.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeValuesTest {
    private val lone = "\ud800"
    private val rule = Rule(id = "r1")

    @Test fun extremeNumbersAreClamped() {
        val wild = rule.copy(
            similarity = Int.MIN_VALUE, delayMin = Int.MAX_VALUE, delayMax = Int.MIN_VALUE,
            pauseMinutes = Int.MAX_VALUE, followUpMinutes = Int.MIN_VALUE,
            schedule = Schedule(days = setOf(-1, 0, 8, Int.MAX_VALUE, 3), start = Int.MIN_VALUE, end = Int.MAX_VALUE),
        )
        val clean = RuleStore.sanitize(wild, now = 1_000L)
        assertEquals(Rule.MIN_SIMILARITY, clean.similarity)
        assertEquals(Rule.MAX_DELAY, clean.delayMin)
        assertEquals(Rule.MAX_DELAY, clean.delayMax)
        assertEquals(Rule.MAX_PAUSE, clean.pauseMinutes)
        assertEquals(1, clean.followUpMinutes)
        assertEquals(setOf(3), clean.schedule?.days)
        assertEquals(0, clean.schedule?.start)
        assertEquals(24 * 60 - 1, clean.schedule?.end)
        assertEquals(Rule.MAX_SIMILARITY, RuleStore.sanitize(rule.copy(similarity = Int.MAX_VALUE)).similarity)
    }

    @Test fun aPauseCannotReachFurtherThanAMonthAhead() {
        val now = 1_700_000_000_000L
        assertEquals(now + Rule.MAX_SNOOZE_MS, RuleStore.sanitize(rule.copy(snoozedUntil = Long.MAX_VALUE), now).snoozedUntil)
        assertEquals(0L, RuleStore.sanitize(rule.copy(snoozedUntil = Long.MIN_VALUE), now).snoozedUntil)
        assertEquals(now + 1000, RuleStore.sanitize(rule.copy(snoozedUntil = now + 1000), now).snoozedUntil)
        // A broken clock must not overflow either.
        assertEquals(Rule.MAX_SNOOZE_MS, RuleStore.sanitize(rule.copy(snoozedUntil = Long.MAX_VALUE), Long.MIN_VALUE).snoozedUntil)
    }

    @Test fun controlCharactersAndLoneSurrogatesAreRemoved() {
        val dirty = rule.copy(
            name = "Hi\u0000 there\u0007$lone",
            trigger = "a\u0000b\nc$lone",
            replies = listOf("one\u0000\ntwo\u202e\u0001"),
            only = listOf("Dana\u0000", "$lone"),
        )
        val clean = RuleStore.sanitize(dirty)
        assertEquals("Hi there", clean.name)
        assertEquals("ab\nc", clean.trigger)
        assertEquals("one\ntwo\u202e", clean.replies.single())
        assertEquals(listOf("Dana", ""), clean.only)
    }

    @Test fun cuttingNeverSplitsAnEmoji() {
        val emoji = "\uD83D\uDE00"
        assertEquals("ab", RuleStore.text("ab$emoji", 3))
        assertEquals("ab$emoji", RuleStore.text("ab$emoji", 4))
        assertEquals(emoji, RuleStore.text(emoji + emoji, 2))
        assertEquals("", RuleStore.text(emoji, 1))
    }

    @Test fun veryLongInputIsCutBeforeItIsWalkedCompletely() {
        val huge = "x".repeat(5_000_000)
        assertEquals(Rule.MAX_REPLY, RuleStore.text(huge, Rule.MAX_REPLY).length)
    }

    @Test fun hugeListsAreCapped() {
        val many = List(10_000) { "n$it" }
        val clean = RuleStore.sanitize(rule.copy(only = many, ignore = many, replies = many))
        assertEquals(Rule.MAX_NAMES, clean.only.size)
        assertEquals(Rule.MAX_NAMES, clean.ignore.size)
        assertEquals(Rule.MAX_REPLIES, clean.replies.size)
    }

    @Test fun neverReplyListSurvivesOddText() {
        val lines = (1..10_000).joinToString("\n") { "entry $it\u0000$lone" }
        assertEquals(NeverReply.MAX_ENTRIES, NeverReply.parse(lines).size)
        assertTrue(NeverReply.parse("\u0000,,\n\n ,").all { it.isNotEmpty() })
        assertFalse(NeverReply.matches(NeverReply.parse(lone), "hello"))
    }

    @Test fun optedOutListIsBoundedOnRead() {
        val stored = (1..10_000).joinToString("\n") { "chat$it" }
        assertTrue(OptOuts.decode(stored).size <= OptOuts.LEGACY_MAX_CHATS)
        assertEquals(0, OptOuts.decode("\n\n \n" + "x".repeat(500)).size)
    }

    @Test fun matchingTextWithBrokenUnicodeNeitherThrowsNorHangs() {
        val message = (lone + "\u0301".repeat(500) + "a").repeat(3)
        assertEquals(MatchResult.NO_MATCH, RuleEngine.evaluate("zzz", message))
        assertEquals(MatchResult.INVALID, RuleEngine.evaluate("(", message))
        assertEquals(MatchResult.NO_MATCH, RuleEngine.evaluate("a", "x".repeat(Rule.MAX_MESSAGE + 1)))
        assertTrue(RuleEngine.similarity(message, message.reversed()) in 0..100)
        assertTrue(RuleEngine.similarity("a".repeat(Rule.MAX_MESSAGE), "b".repeat(Rule.MAX_MESSAGE)) in 0..100)
    }

    @Test fun loopLimitsSurviveExtremes() {
        assertEquals(LoopLimits(1, 60), LoopLimits.of(Int.MIN_VALUE, Int.MAX_VALUE))
        assertEquals(60_000L, LoopLimits.of(Int.MAX_VALUE, 1).cooldownMs)
    }
}
