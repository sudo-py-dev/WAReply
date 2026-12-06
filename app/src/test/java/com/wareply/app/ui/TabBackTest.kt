package com.wareply.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TabBackTest {
    private fun source(name: String) = File("src/main/java/com/wareply/app/ui/$name").readText()

    @Test fun `settings and statistics have no back arrow`() {
        assertTrue(source("SettingsScreen.kt").contains("SubPage(stringResource(R.string.settings), null)"))
        val stats = source("StatsScreen.kt").substringAfter("fun StatsScreen(")
        assertFalse(stats.contains("ArrowBack"))
        assertFalse(stats.contains("navigationIcon"))
    }

    @Test fun `pushed pages keep their back arrow`() {
        val page = source("SettingsScreen.kt").substringAfter("fun SubPage(").substringBefore("title = { Text(title) }")
        assertTrue(page.contains("if (onBack != null)"))
        assertTrue(source("SettingsScreen.kt").contains("ArrowBack"))
    }

    @Test fun `system back still leaves a tab for Home`() {
        val main = File("src/main/java/com/wareply/app/MainActivity.kt").readText()
        assertTrue(main.contains("BackHandler(enabled = state.page != Page.HOME) { leave() }"))
    }
}
