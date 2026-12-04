// Freshness boundaries for notifications delivered around a listener reconnect.
package com.wareply.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerSessionTest {
    @Test fun reconnectDoesNotReplayMessagesFromBeforeTheConnection() {
        val session = ListenerSession(100_000L)
        assertFalse(session.accepts(99_999L, 100_001L))
        assertTrue(session.accepts(100_000L, 100_001L))
    }

    @Test fun connectedListenerRejectsStaleAndFutureMessageTimes() {
        val session = ListenerSession(1L)
        assertFalse(session.accepts(39_999L, 100_000L))
        assertTrue(session.accepts(40_000L, 100_000L))
        assertTrue(session.accepts(100_000L, 100_000L))
        assertFalse(session.accepts(100_001L, 100_000L))
    }
}
