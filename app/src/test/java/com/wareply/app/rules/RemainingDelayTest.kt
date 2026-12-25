// A rule's delay counts from the incoming message, so time spent on a server's answer is not added on top.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class RemainingDelayTest {
    @Test fun `time spent waiting on the network is taken off the delay`() {
        assertEquals(7_000L, ReplyBuilder.remainingDelay(delayMillis = 10_000L, spentMillis = 3_000L))
    }

    @Test fun `an answer slower than the delay is sent at once`() {
        assertEquals(0L, ReplyBuilder.remainingDelay(10_000L, 25_000L))
    }

    @Test fun `no time spent leaves the whole delay`() {
        assertEquals(10_000L, ReplyBuilder.remainingDelay(10_000L, 0L))
        // A clock that seems to go back never makes the wait longer.
        assertEquals(10_000L, ReplyBuilder.remainingDelay(10_000L, -500L))
    }

    @Test fun `a rule without a delay stays without one`() {
        assertEquals(0L, ReplyBuilder.remainingDelay(0L, 2_000L))
    }
}
