// When the automatic update check runs and when its dialog opens.
package com.wareply.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateScheduleTest {
    private val hour = UpdateSchedule.MIN_GAP_MS
    private val now = 10 * hour

    @Test fun `a fresh start always checks, so the banner survives a restart`() {
        assertTrue(UpdateSchedule.due(now, now - 1, Updates.Status.IDLE))
    }

    @Test fun `checks again once an hour after finding nothing or failing`() {
        for (status in listOf(Updates.Status.UP_TO_DATE, Updates.Status.FAILED)) {
            assertTrue(status.name, UpdateSchedule.due(now, now - hour, status))
            assertFalse(status.name, UpdateSchedule.due(now, now - hour + 1, status))
        }
    }

    @Test fun `never interrupts a check, a download or a found update`() {
        for (busy in listOf(Updates.Status.CHECKING, Updates.Status.DOWNLOADING, Updates.Status.AVAILABLE, Updates.Status.READY)) {
            assertFalse(busy.name, UpdateSchedule.due(now, 0L, busy))
        }
    }

    @Test fun `a clock set back counts as due`() {
        assertTrue(UpdateSchedule.due(now, now + hour, Updates.Status.UP_TO_DATE))
    }

    @Test fun `automatic downloads are opt in and attempted once per version`() {
        val two = Version.parse("0.1.0-alpha.2")
        val three = Version.parse("0.1.0-alpha.3")
        assertFalse(UpdateSchedule.shouldAutoDownload(two, false, null))
        assertFalse(UpdateSchedule.shouldAutoDownload(null, true, null))
        assertTrue(UpdateSchedule.shouldAutoDownload(two, true, null))
        assertFalse(UpdateSchedule.shouldAutoDownload(two, true, two))
        assertTrue(UpdateSchedule.shouldAutoDownload(three, true, two))
    }

    @Test fun `the dialog opens once per version`() {
        val two = Version.parse("0.1.0-alpha.2")
        val three = Version.parse("0.1.0-alpha.3")
        assertTrue(UpdateSchedule.shouldPrompt(two, null))
        assertFalse(UpdateSchedule.shouldPrompt(two, two))
        assertTrue(UpdateSchedule.shouldPrompt(three, two))
        assertFalse(UpdateSchedule.shouldPrompt(null, null))
    }
}
