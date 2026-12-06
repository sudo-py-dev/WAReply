package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeSetupTest {
    private val home = File("src/main/java/com/wareply/app/ui/HomeScreen.kt").readText()

    @Test fun `home has no setup checklist next to the status card`() {
        assertFalse(home.contains("SetupCard"))
        assertFalse(home.contains("R.string.setup_title"))
        assertFalse(home.contains("R.string.setup_access"))
        assertFalse(home.contains("R.string.setup_on"))
    }

    @Test fun `the status card is the one place that fixes access and turns automation on`() {
        val card = home.substringAfter("private fun StatusCard(").substringBefore("private fun ")
        assertTrue(card.contains("HomeStatus.NO_ACCESS -> openAccessSettings"))
        assertTrue(card.contains("HomeStatus.DISCONNECTED -> reconnect"))
        assertTrue(card.contains("vm.setEnabled(it)"))
        assertEquals(1, Regex("StatusCard\\(state").findAll(home).count { true } - 1)
    }

    @Test fun `without rules the access banner is the only access prompt`() {
        assertTrue(home.contains("!accessGranted && rules.isEmpty()"))
    }
}
