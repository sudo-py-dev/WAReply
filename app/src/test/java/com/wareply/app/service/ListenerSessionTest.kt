// Freshness boundaries for notifications delivered around a listener reconnect.
package com.wareply.app.service

import com.wareply.app.rules.OptCommand
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerSessionTest {
    @Test fun olderResumeCannotUndoAnOptOutEvenWhenNoReplyWasSent() {
        val session = ListenerSession(0L)
        val earlier = ListenerSession.Command(10L, OptCommand.RESUME, latest = true)
        val stop = ListenerSession.Command(20L, OptCommand.STOP, latest = true)
        val sameTime = ListenerSession.Command(20L, OptCommand.RESUME, latest = true)
        assertFalse(session.recordCommands("chat", listOf(earlier)) { false })
        assertTrue(session.recordCommands("chat", listOf(stop)) { true })
        assertFalse(session.recordCommands("chat", listOf(earlier, sameTime)) { error("stale or ambiguous resume") })
        assertTrue(session.isLastStop("chat", 20L))
        val newer = ListenerSession.Command(30L, OptCommand.RESUME, latest = true)
        assertFalse(session.recordCommands("chat", listOf(newer)) { false })
        assertFalse(session.isLastStop("chat", 20L))
    }

    @Test fun stopInABundleAppliesEvenWhenTheLatestMessageIsOrdinary() {
        val session = ListenerSession(0L)
        val stop = ListenerSession.Command(20L, OptCommand.STOP, latest = false)
        assertFalse(session.recordCommands("chat", listOf(stop)) { true })
        assertTrue(session.isLastStop("chat", 20L))
    }

    @Test fun noHandoffWhileANotificationMayContainAnUnprocessedStop() {
        val session = ListenerSession(0L)
        session.notificationQueued()
        session.notificationQueued()
        session.notificationInspected()
        assertFalse(session.handOver { error("handoff before inspection") })
        session.notificationInspected()
        assertTrue(session.handOver { true })
    }

    @Test fun notificationUpdatesDoNotCountTheSameMessageAgain() {
        val session = ListenerSession(0L)
        assertTrue(session.recordReceived("notification", 10L))
        assertFalse(session.recordReceived("notification", 10L))
        assertTrue(session.recordReceived("notification", 11L))
        assertFalse(session.recordReceived("notification", 10L))
    }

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
