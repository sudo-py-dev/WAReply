// Guards right-to-left layout: start and end instead of left and right.
package com.wareply.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RtlLayoutTest {
    @Test fun screensUseStartAndEndNotLeftAndRight() {
        val screens = File("src/main/java/com/wareply/app").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("no screens found", screens.isNotEmpty())
        val banned = listOf("TextAlign.Left", "TextAlign.Right", "padding(left", "padding(right", "Alignment.CenterLeft", "Alignment.CenterRight")
        screens.forEach { file ->
            val text = file.readText()
            banned.forEach { assertFalse("${file.name} uses $it", text.contains(it)) }
        }
    }
}
