package com.wareply.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RulePreviewTest {
    @Test fun `the editor has no home-row preview`() {
        val editor = File("src/main/java/com/wareply/app/ui/EditorScreen.kt").readText()
        assertFalse(editor.contains("RulePreview"))
        assertFalse(File("src/main/java/com/wareply/app/ui/RulePreview.kt").exists())
        assertFalse(File("src/main/res/values/strings.xml").readText().contains("preview_title"))
    }

    @Test fun `the editor still opens with the first step`() {
        val editor = File("src/main/java/com/wareply/app/ui/EditorScreen.kt").readText()
        assertTrue(editor.contains("TriggerStep(rule"))
    }
}
