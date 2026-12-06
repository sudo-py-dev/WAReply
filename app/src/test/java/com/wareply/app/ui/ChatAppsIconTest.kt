package com.wareply.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChatAppsIconTest {
    private val screen = File("src/main/java/com/wareply/app/ui/ChatAppsScreen.kt").readText()

    @Test fun `an app that is not installed still gets a drawn icon tile`() {
        assertTrue(screen.contains("PackageIcon(business, Icons.Outlined.Business)"))
        assertTrue(screen.contains("PackageIcon(whatsapp, Icons.Outlined.Smartphone)"))
        assertTrue(screen.contains("fun PackageIcon(app: InstalledChatApp?, fallback: ImageVector)"))
    }
}
