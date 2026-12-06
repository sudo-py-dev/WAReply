package com.wareply.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DoodleSettingTest {
    private val home = File("src/main/java/com/wareply/app/ui/HomeScreen.kt").readText()
    private val prefs = File("src/main/java/com/wareply/app/AppPrefs.kt").readText()

    @Test fun `the pattern is off until the user turns it on`() {
        assertFalse(DoodleSetting.on)
        assertTrue(prefs.contains("getBoolean(DOODLE, false)"))
    }

    @Test fun `the rule list draws the pattern only when the setting is on`() {
        assertTrue(home.contains("enabled = DoodleSetting.on"))
    }
}
