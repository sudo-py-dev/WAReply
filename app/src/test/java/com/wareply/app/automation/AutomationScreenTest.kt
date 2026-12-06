package com.wareply.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// The automation pages show action and extra names for the user to copy. They must be the ones the app
// really listens for and really sends.
class AutomationScreenTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val screen = File("src/main/java/com/wareply/app/ui/AutomationScreen.kt").readText()

    @Test fun `the receiver listens for exactly the actions the page shows`() {
        val receiver = manifest.substringAfter("automation.AutomationReceiver").substringBefore("</receiver>")
        val declared = Regex("<action android:name=\"([^\"]+)\"").findAll(receiver).map { it.groupValues[1] }.toSet()
        val shown = setOf(Automation.ACTION_ENABLE, Automation.ACTION_DISABLE, Automation.ACTION_TOGGLE)
        assertEquals(shown, declared)
        shown.forEach { assertTrue(it, screen.contains(it.substringAfterLast('.').let { name -> "Automation.ACTION_$name" })) }
    }

    @Test fun `the page lists every extra the reply event carries`() {
        listOf("EVENT_REPLIED", "EXTRA_RULE", "EXTRA_GROUP", "EXTRA_TIME", "EXTRA_TOKEN").forEach {
            assertTrue(it, screen.contains("Automation.$it"))
        }
        val event = Automation.replied(EventTarget.TASKER, "Hours", true, 5L)!!
        assertEquals("net.dinglisch.android.taskerm", event.packageName)
        assertEquals(Automation.EVENT_REPLIED, event.action)
    }

    @Test fun `a command needs the code and the switch`() {
        assertEquals(null, Automation.parse(Automation.ACTION_ENABLE, "x", "x", allowed = false))
        assertEquals(null, Automation.parse(Automation.ACTION_ENABLE, null, "x", allowed = true))
        assertEquals(Command.TOGGLE, Automation.parse(Automation.ACTION_TOGGLE, "x", "x", allowed = true))
    }
}
