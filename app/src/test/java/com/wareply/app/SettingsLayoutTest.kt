// Guards right-to-left layout: start and end instead of left and right, and text that follows its own direction.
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
