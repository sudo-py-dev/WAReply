package com.wareply.app.rules

import com.wareply.app.rules.ReplyGuard.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyGuardTest {
    private val limits = LoopLimits.of(cooldownSeconds = 5, perMinute = 3)

    @Test fun `a dropped reply does not start the pause`() {
        val guard = ReplyGuard()
        assertEquals(Result.OK, guard.check("d:a", 0L, limits))
        guard.begin("d:a")
        guard.dropped("d:a")
        assertEquals(Result.OK, guard.check("d:a", 1000L, limits))
    }

    @Test fun `a sent reply starts the pause for its chat only`() {
        val guard = ReplyGuard()
        guard.begin("d:a")
        guard.sent("d:a", 0L)
        assertEquals(Result.COOLDOWN, guard.check("d:a", 4999L, limits))
        assertEquals(Result.OK, guard.check("d:a", 5000L, limits))
        assertEquals(Result.OK, guard.check("d:b", 1000L, limits))
    }

    @Test fun `a chat with a reply still waiting cannot start a second one`() {
        val guard = ReplyGuard()
        guard.begin("d:a")
        assertEquals(Result.COOLDOWN, guard.check("d:a", 60_000L, limits))
        guard.dropped("d:a")
        assertEquals(Result.OK, guard.check("d:a", 60_001L, limits))
    }

    @Test fun `only sent replies and waiting ones count toward the minute cap`() {
        val guard = ReplyGuard()
        repeat(2) { guard.begin("d:$it"); guard.dropped("d:$it") }
        assertEquals(Result.OK, guard.check("d:x", 0L, limits))
        listOf("d:1", "d:2", "d:3").forEach { guard.begin(it); guard.sent(it, 0L) }
        assertEquals(Result.RATE_LIMIT, guard.check("d:4", 1000L, limits))
        assertEquals(Result.OK, guard.check("d:4", 60_001L, limits))
    }

    @Test fun `clearing waiting replies frees their chats`() {
        val guard = ReplyGuard()
        guard.begin("d:a")
        guard.clearInFlight()
        assertEquals(Result.OK, guard.check("d:a", 0L, limits))
    }
}
