// A scheduled reply blocks repeats, but only a sent reply is remembered for good.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingHistoryTest {
    private class Stored : ReplyHistory {
        val seen = HashSet<String>()
        val last = HashMap<String, Long>()
        var turn: Pair<String, Long>? = null
        override fun isNewChat(chatKey: String) = chatKey !in seen
        override fun lastReply(ruleId: String, chatKey: String) = last["$ruleId|$chatKey"]
        override fun lastRule(chatKey: String) = turn
    }

    private val stored = Stored()
    private val saved = ArrayList<List<Any>>()
    private var now = 1_000_000L
    private val history = PendingHistory(stored, { rule, chat, at, once -> saved.add(listOf(rule, chat, at, once)) }, { now })

    @Test fun aScheduledReplyCountsAsAnsweredSoItCannotFireTwice() {
        history.hold("r1", "d:dana", now, once = true)
        assertFalse(history.isNewChat("d:dana"))
        assertEquals(now, history.lastReply("r1", "d:dana"))
        assertEquals("r1" to now, history.lastRule("d:dana"))
        assertTrue(history.answeredOnce("r1", "d:dana"))
        assertTrue(history.isNewChat("d:omar"))
        assertNull(history.lastReply("r2", "d:dana"))
    }

    @Test fun nothingIsStoredUntilTheReplyIsSent() {
        val id = history.hold("r1", "d:dana", now, once = false)
        assertTrue(saved.isEmpty())
        now += 300_000L
        history.commit(id)
        assertEquals(listOf(listOf<Any>("r1", "d:dana", now, false)), saved)
        history.commit(id)
        assertEquals(1, saved.size)
    }

    @Test fun aReplyThatIsNotSentLeavesNoMark() {
        val id = history.hold("r1", "d:dana", now, once = true)
        history.release(id)
        assertTrue(history.isNewChat("d:dana"))
        assertFalse(history.answeredOnce("r1", "d:dana"))
        assertNull(history.lastRule("d:dana"))
        history.commit(id)
        assertTrue(saved.isEmpty())
    }

    @Test fun releaseAllForgetsEveryWaitingReply() {
        history.hold("r1", "d:dana", now, once = false)
        history.hold("r2", "g:team", now, once = false)
        history.releaseAll()
        assertTrue(history.isNewChat("d:dana"))
        assertTrue(history.isNewChat("g:team"))
    }

    @Test fun aStaleMarkExpires() {
        history.hold("r1", "d:dana", now, once = false)
        now += 11 * 60 * 1000L
        assertTrue(history.isNewChat("d:dana"))
        assertNull(history.lastReply("r1", "d:dana"))
    }

    @Test fun storedHistoryStillApplies() {
        stored.seen.add("d:dana")
        stored.last["r1|d:dana"] = 500L
        stored.turn = "r1" to 500L
        assertFalse(history.isNewChat("d:dana"))
        assertEquals(500L, history.lastReply("r1", "d:dana"))
        assertEquals("r1" to 500L, history.lastRule("d:dana"))
        history.hold("r2", "d:dana", now, once = false)
        assertEquals("r2" to now, history.lastRule("d:dana"))
        assertEquals(500L, history.lastReply("r1", "d:dana"))
    }

    @Test fun theHoldStillCountsWhileTheReplyIsBeingSaved() {
        var newWhileSaving: Boolean? = null
        lateinit var checking: PendingHistory
        checking = PendingHistory(stored, { _, chat, _, _ -> newWhileSaving = checking.isNewChat(chat) }, { now })
        val id = checking.hold("r1", "d:dana", now, once = true)
        checking.commit(id)
        assertEquals(false, newWhileSaving)
        assertTrue(checking.isNewChat("d:dana"))
        checking.commit(id)
    }
}
