package com.wareply.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundRepliesTest {
    @Test fun `background priority is only for enabled automation with listener access and a visible alert`() {
        assertTrue(keepRepliesInForeground(automationOn = true, listenerAccess = true, statusAlertAllowed = true))
        assertFalse(keepRepliesInForeground(automationOn = false, listenerAccess = true, statusAlertAllowed = true))
        assertFalse(keepRepliesInForeground(automationOn = true, listenerAccess = false, statusAlertAllowed = true))
        assertFalse(keepRepliesInForeground(automationOn = true, listenerAccess = true, statusAlertAllowed = false))
    }
}
