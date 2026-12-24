package com.wareply.app.ui.home

import com.wareply.app.rules.Rule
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

    @Test fun `a reconnect on resume never looks like lost access`() {
        assertEquals(HomeStatus.CONNECTING, homeStatus(access = true, connected = false, enabled = true, waitingForListener = true))
        assertEquals(HomeStatus.OK, homeStatus(access = true, connected = true, enabled = true, waitingForListener = true))
        assertEquals(HomeStatus.DISCONNECTED, homeStatus(access = true, connected = false, enabled = true, waitingForListener = false))
        assertEquals(HomeStatus.NO_ACCESS, homeStatus(access = false, connected = false, enabled = true, waitingForListener = true))
        assertFalse(HomeStatus.CONNECTING.isError)
    }

    @Test fun `a switched off app stays off through a disconnect and reconnect`() {
        assertEquals(HomeStatus.OFF, homeStatus(access = true, connected = false, enabled = false, waitingForListener = true))
        assertEquals(HomeStatus.OFF, homeStatus(access = true, connected = false, enabled = false))
        assertEquals(HomeStatus.OFF, homeStatus(access = true, connected = true, enabled = false))
        assertEquals(HomeStatus.OK, homeStatus(access = true, connected = true, enabled = true))
    }

    @Test fun `with every rule off it does not say replies are on`() {
        assertEquals(HomeStatus.NO_RULE_ON, homeStatus(access = true, connected = true, enabled = true, anyRuleOn = false))
        // The switch and access problems still come first.
        assertEquals(HomeStatus.OFF, homeStatus(access = true, connected = true, enabled = false, anyRuleOn = false))
        assertEquals(HomeStatus.NO_ACCESS, homeStatus(access = false, connected = true, enabled = true, anyRuleOn = false))
        assertFalse(HomeStatus.NO_RULE_ON.isError)
    }

    @Test fun `follow-ups alone do not count as a rule that is on`() {
        val parent = Rule(id = "p", trigger = "menu", enabled = false)
        val child = Rule(id = "c", parentId = "p", trigger = "1")
        assertFalse(anyRuleOn(listOf(parent, child)))
        assertTrue(anyRuleOn(listOf(parent.copy(enabled = true), child)))
        assertFalse(anyRuleOn(emptyList()))
    }

    @Test fun `only access problems are errors`() {
        assertTrue(HomeStatus.NO_ACCESS.isError)
        assertTrue(HomeStatus.DISCONNECTED.isError)
        assertFalse(HomeStatus.OFF.isError)
        assertFalse(HomeStatus.OK.isError)
    }
}
