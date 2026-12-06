package com.wareply.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RulePreviewTest {
    private val editor = File("src/main/java/com/wareply/app/ui/EditorScreen.kt").readText()
    private val preview = File("src/main/java/com/wareply/app/ui/RulePreview.kt").readText()

    @Test fun `the editor shows the preview before the first step`() {
        assertTrue(editor.indexOf("RulePreview(rule)") in 0 until editor.indexOf("TriggerStep(rule"))
    }

    @Test fun `the preview uses the same chip and badges as the home row`() {
        assertTrue(preview.contains("triggerInfo(rule)"))
        assertTrue(preview.contains("badgesOf(rule)"))
    }
}
