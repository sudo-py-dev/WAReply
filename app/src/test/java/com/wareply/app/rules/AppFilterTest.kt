// Exercises the app-wide checks the test chat reports before any rule runs.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppFilterTest {
    @Test fun neverReplyWinsOverOptOut() {
        assertEquals(AppFilter.NEVER_REPLY, AppFilters.check(NeverReply.parse("stop"), "stop", "start", "Stop"))
    }

    @Test fun optOutWordsAreFoundIgnoringCaseAndSpacing() {
        assertEquals(AppFilter.STOP, AppFilters.check(NeverReply.parse(""), "stop", "start", "  STOP "))
        assertEquals(AppFilter.RESUME, AppFilters.check(NeverReply.parse(""), "stop", "start", "Start"))
    }

    @Test fun ordinaryMessagesAndEmptySettingsPass() {
        assertNull(AppFilters.check(NeverReply.parse("Reacted*"), "stop", "start", "hello there"))
        assertNull(AppFilters.check(NeverReply.parse(""), "", "", "stop"))
        assertNull(AppFilters.check(NeverReply.parse(""), "stop", "start", "stop it please"))
        assertNull(AppFilters.check(NeverReply.parse("\u0000"), "\ud800", "", "hello"))
    }
}
