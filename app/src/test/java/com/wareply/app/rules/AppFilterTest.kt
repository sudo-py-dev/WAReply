// Exercises the app-wide checks the test chat reports before any rule runs.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppFilterTest {
    @Test fun neverReplyWinsOverOptOut() {
        assertEquals(AppFilter.NEVER_REPLY, AppFilters.check("stop", "stop", "start", "Stop"))
    }

    @Test fun optOutWordsAreFoundIgnoringCaseAndSpacing() {
        assertEquals(AppFilter.STOP, AppFilters.check("", "stop", "start", "  STOP "))
        assertEquals(AppFilter.RESUME, AppFilters.check("", "stop", "start", "Start"))
    }

    @Test fun ordinaryMessagesAndEmptySettingsPass() {
        assertNull(AppFilters.check("Reacted*", "stop", "start", "hello there"))
        assertNull(AppFilters.check("", "", "", "stop"))
        assertNull(AppFilters.check("", "stop", "start", "stop it please"))
        assertNull(AppFilters.check("\u0000", "\ud800", "", "hello"))
    }
}
