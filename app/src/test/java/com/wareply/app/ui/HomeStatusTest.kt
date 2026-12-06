package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusTest {
    @Test fun `missing access is reported before anything else`() {
        assertEquals(HomeStatus.NO_ACCESS, homeStatus(access = false, connected = false, enabled = false))
        assertEquals(HomeStatus.NO_ACCESS, homeStatus(access = false, connected = true, enabled = true))
    }

    @Test fun `granted access with no bound listener is its own state`() {
        assertEquals(HomeStatus.DISCONNECTED, homeStatus(access = true, connected = false, enabled = true))
    }

    @Test fun `a switched off app is off, and everything fine is ok`() {
        assertEquals(HomeStatus.OFF, homeStatus(access = true, connected = true, enabled = false))
        assertEquals(HomeStatus.OK, homeStatus(access = true, connected = true, enabled = true))
    }

    @Test fun `only access problems are errors`() {
        assertTrue(HomeStatus.NO_ACCESS.isError)
        assertTrue(HomeStatus.DISCONNECTED.isError)
        assertFalse(HomeStatus.OFF.isError)
        assertFalse(HomeStatus.OK.isError)
    }
}
