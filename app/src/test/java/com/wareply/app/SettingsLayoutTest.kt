// Guards the shape of the main Settings page: rows that open screens, never inputs.
package com.wareply.app

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLayoutTest {
    private fun source(name: String): String {
        val file = listOf("src/main/java/com/wareply/app/ui/$name", "app/src/main/java/com/wareply/app/ui/$name")
            .map(::File).first { it.exists() }
        return file.readText()
    }

    @Test fun mainSettingsHasNoTextInputs() {
        val main = source("SettingsScreen.kt")
        val screen = main.substring(main.indexOf("fun SettingsScreen("), main.indexOf("private fun AppearanceRows("))
        listOf("OutlinedTextField", "TextField(", "placeholder =", "NeverReplyField").forEach {
            assertFalse("Settings must not contain $it", screen.contains(it))
        }
    }

    @Test fun settingsRowsAreKeptToOneLine() {
        assertTrue(source("SettingsScreen.kt").contains("LocalSingleLineRows provides true"))
    }

    @Test fun theMovedInputsLiveOnTheirOwnScreens() {
        val screens = source("NeverReplyScreens.kt")
        assertTrue(screens.contains("fun NeverReplyScreen("))
        assertTrue(screens.contains("fun OptOutScreen("))
    }
}
