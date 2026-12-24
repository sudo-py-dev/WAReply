package com.wareply.app.ui

import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.editor.ReplyKind
import com.wareply.app.ui.editor.withKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetSetupTest {
    @Test fun `a bad sheet link is a save problem`() {
        val rule = Rule(id = "a", sheetUrl = "https://example.com/sheet")
        assertEquals(listOf(RuleProblem.SHEET_INVALID), sheetProblems(rule))
        assertTrue(RuleProblem.SHEET_INVALID in ruleProblems(rule))
    }

    @Test fun `a good sheet link or no link is no problem`() {
        assertTrue(sheetProblems(Rule(id = "a")).isEmpty())
        val good = Rule(id = "a", sheetUrl = "https://docs.google.com/spreadsheets/d/abc/export?format=csv")
        assertTrue(sheetProblems(good).isEmpty())
        assertFalse(RuleProblem.SHEET_INVALID in ruleProblems(good))
    }

    @Test fun `picking sheets answers any message`() {
        val rule = Rule(id = "a", kind = TriggerKind.TEXT, trigger = "hi")
        assertEquals(TriggerKind.ANY, rule.withKind(ReplyKind.SHEET).kind)
    }

    @Test fun `picking sheets keeps a first message trigger`() {
        val rule = Rule(id = "a", kind = TriggerKind.FIRST_MESSAGE)
        assertEquals(TriggerKind.FIRST_MESSAGE, rule.withKind(ReplyKind.SHEET).kind)
    }

    @Test fun `picking text leaves the trigger alone`() {
        val rule = Rule(id = "a", kind = TriggerKind.TEXT, trigger = "hi")
        assertEquals(TriggerKind.TEXT, rule.withKind(ReplyKind.TEXT).kind)
    }
}
