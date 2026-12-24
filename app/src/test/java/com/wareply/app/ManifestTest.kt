package com.wareply.app

import com.wareply.app.automation.Automation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManifestTest {
    // Screens are edge to edge and place their own keyboard padding. Without adjustResize the system
    // also pans the whole window, which pushes the top bar and content under the status bar.
    @Test fun `the main activity resizes for the keyboard instead of panning`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val main = manifest.substringAfter("android:name=\".MainActivity\"").substringBefore(">")
        assertTrue(main.contains("android:windowSoftInputMode=\"adjustResize\""))
    }

    private val manifest get() = File("src/main/AndroidManifest.xml").readText()

    @Test fun `cleartext traffic is off in the manifest and the network config`() {
        assertTrue(manifest.contains("android:usesCleartextTraffic=\"false\""))
        assertTrue(manifest.contains("android:networkSecurityConfig=\"@xml/network_security_config\""))
        val config = File("src/main/res/xml/network_security_config.xml").readText()
        assertTrue(config.contains("cleartextTrafficPermitted=\"false\""))
        assertFalse(config.contains("cleartextTrafficPermitted=\"true\""))
        assertFalse(config.contains("<domain-config"))
        assertFalse(config.contains("src=\"user\""))
    }

    // WAKE_LOCK holds the CPU only while a delayed reply waits; Android grants it at install without asking.
    @Test fun `the app only asks for known permissions and does not back up`() {
        val permissions = Regex("<uses-permission android:name=\"([^\"]+)\"").findAll(manifest).map { it.groupValues[1] }.toSet()
        assertEquals(
            setOf(
                "android.permission.POST_NOTIFICATIONS",
                "android.permission.INTERNET",
                "android.permission.WAKE_LOCK",
                "android.permission.RECEIVE_BOOT_COMPLETED",
                "android.permission.FOREGROUND_SERVICE",
                "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
                "android.permission.RECORD_AUDIO",
            ),
            permissions,
        )
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
    }

    @Test fun `only the launcher activity and the token checked receiver are exported`() {
        val exported = Regex("<(activity|service|receiver|provider) android:name=\"([^\"]+)\"[^>]*android:exported=\"true\"")
            .findAll(manifest).map { it.groupValues[2] }.toSet()
        assertEquals(setOf(".MainActivity", ".automation.AutomationReceiver"), exported)
    }

    @Test fun `the automation receiver listens for exactly the documented actions`() {
        val receiver = manifest.substringAfter("automation.AutomationReceiver").substringBefore("</receiver>")
        val declared = Regex("<action android:name=\"([^\"]+)\"").findAll(receiver).map { it.groupValues[1] }.toSet()
        assertEquals(setOf(Automation.ACTION_ENABLE, Automation.ACTION_DISABLE, Automation.ACTION_TOGGLE), declared)
    }
}
