// Discard prompts should reflect edits to the current rule.
package com.wareply.app.ui

import com.wareply.app.rules.Rule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftTest {
    @Test
    fun newRuleAndFollowUpAreCleanUntilEdited() {
        val rule = Rule(id = "new-rule")
        val followUp = Rule(id = "new-follow-up", parentId = "parent")

        for (initial in listOf(rule, followUp)) {
            val draft = Draft(initial, original = null)
            assertFalse(UiState(stack = listOf(draft)).dirty)
            val edited = draft.copy(rule = initial.copy(name = "Changed"))
            assertTrue(UiState(stack = listOf(edited)).dirty)
            assertFalse(UiState(stack = listOf(edited.copy(rule = initial))).dirty)
        }
    }
}
