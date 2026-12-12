package com.wareply.app.service

import com.wareply.app.rules.Conversation
import com.wareply.app.rules.LoopLimits
import com.wareply.app.rules.MultiPartReply
import com.wareply.app.rules.ReplyGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyDeliveryTest {
    private val guard = ReplyGuard()
    private val sent = mutableListOf<Int>()
    private val limits = LoopLimits.of(cooldownSeconds = 1, perMinute = 1)

    private fun delivery(ticket: ReplyGuard.Ticket) = MultiPartReply<Unit>(
        { _, part -> sent.add(part) },
        { Unit },
        { !ticket.cancelled },
    )

    @Test fun `STOP revokes queued work and later parts even if the chat resumes`() {
        val multipart = guard.begin("chat")
        val parts = delivery(multipart)
        parts.send(Unit, 0)
        guard.sent(multipart, 0L, hasMore = true)
        val pending = guard.begin("chat")

        guard.cancelChat("chat")
        val resumed = guard.begin("chat")
        assertNull(delivery(pending).send(Unit, 0))
        assertNull(parts.send(Unit, 1))
        assertFalse(resumed.cancelled)
        assertEquals(listOf(0), sent)
    }

    @Test fun `Cancel drops one waiting reply and leaves the chat available`() {
        val queue = PendingReplyQueue<ReplyGuard.Ticket>(10)
        var releases = 0
        val cancelled = guard.begin("chat") { releases++ }
        val (id, _) = queue.add { cancelled }
        queue.take(id)?.let(guard::dropped)
        queue.take(id)?.let { delivery(it).send(Unit, 0) }
        guard.dropped(cancelled)
        assertNull(delivery(cancelled).send(Unit, 0))
        assertTrue(sent.isEmpty())
        assertEquals(1, releases)
        assertEquals(ReplyGuard.Result.OK, guard.check("chat", 1L, limits))
    }

    @Test fun `a timer that already took its entry cannot be claimed again by Cancel`() {
        val queue = PendingReplyQueue<ReplyGuard.Ticket>(10)
        val (id, _) = queue.add { guard.begin("chat") }
        queue.take(id)?.let { delivery(it).send(Unit, 0) }
        queue.take(id)?.let(guard::dropped)
        assertEquals(listOf(0), sent)
    }

    @Test fun `a reconnect prevents late results from releasing the new reply`() {
        val old = guard.begin("chat")
        guard.clearInFlight()
        val current = guard.begin("chat")
        guard.dropped(old)
        assertNull(delivery(old).send(Unit, 0))
        assertEquals(ReplyGuard.Result.COOLDOWN, guard.check("chat", 1L, limits))
        delivery(current).send(Unit, 0)
        assertEquals(listOf(0), sent)
    }

    @Test fun `replacement uses the existing slot and cancels the old network result`() {
        val old = guard.begin("chat")
        assertEquals(ReplyGuard.Result.OK, guard.check("chat", 1L, limits, replace = true))
        val replacement = guard.begin("chat")
        assertNull(delivery(old).send(Unit, 0))
        delivery(replacement).send(Unit, 0)
        assertEquals(listOf(0), sent)
    }

    @Test fun `multipart rechecks eligibility after resolving a replacement action`() {
        var allowed = true
        val parts = MultiPartReply<String>(
            { action, part -> if (action == "fresh") sent.add(part) else false },
            { allowed = false; "fresh" },
            { allowed },
        )
        assertNull(parts.send("expired", 1))
        assertTrue(sent.isEmpty())
    }

    @Test fun `replacement requires a stable chat identity`() {
        val original = Conversation(true, "Family", "Sender", null, source = "chat.app")
        assertFalse(sameReplyRecipient(original, original))
        assertFalse(sameReplyRecipient(original.copy(id = "one"), original.copy(id = "two")))
        assertTrue(sameReplyRecipient(original.copy(id = "one"), original.copy(id = "one", title = "Renamed")))
    }
}
