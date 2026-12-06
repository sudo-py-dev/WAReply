// Guards the grouped settings navigation and the placement of its inputs.
package com.wareply.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test fun relatedReplyOptionsHaveOneEntryPointPerScope() {
        val root = source("SettingsScreen.kt")
        listOf("RULE_DEFAULTS", "REPLY_SAFEGUARDS").forEach { page ->
            assertTrue(root.contains("vm.openScreen(Page.$page)"))
        }
        val defaults = source("DefaultsScreen.kt").substringAfter("SubPage(")
        listOf("RecipientOptions(", "DelayOptions(").forEach { assertTrue(defaults.contains(it)) }
        val safeguards = source("NeverReplyScreens.kt").substringAfter("SubPage(").substringBefore("@Composable")
        listOf("LoopLimitsOptions(", "OptOutOptions(", "NeverReplyOptions(").forEach {
            assertTrue(safeguards.contains(it))
        }
    }

    @Test fun screensUseStartAndEndNotLeftAndRight() {
        val dir = listOf("src/main/java/com/wareply/app/ui", "app/src/main/java/com/wareply/app/ui").map(::File).first { it.exists() }
        val banned = listOf("TextAlign.Left", "TextAlign.Right", "padding(left", "padding(right", "Alignment.CenterLeft", "Alignment.CenterRight")
        dir.listFiles().orEmpty().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText()
            banned.forEach { assertFalse("${file.name} uses $it", text.contains(it)) }
        }
    }

    @Test fun chatNamesAndKeywordsOnHomeFollowTheirOwnDirection() {
        listOf("RuleCard.kt", "HomeToday.kt").forEach { name ->
            assertTrue("$name must set TextDirection.Content", source(name).contains("TextDirection.Content"))
        }
    }
}

