// Opening a follow-up after a background save, when the user may already have left the editor.
package com.wareply.app.ui

import com.wareply.app.rules.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FollowUpStackTest {
    private val parent = Rule(id = "parent", trigger = "menu")
    private val child = Rule(id = "child", parentId = "parent", trigger = "1")

    @Test
    fun opensTheFollowUpAboveItsParent() {
        val stack = openFollowUp(listOf(Draft(parent, null)), parent, child)
        assertEquals(listOf(Page.FOLLOW_UPS, Page.EDITOR), stack.map { it.page })
        assertEquals(parent, stack[0].original)
        assertEquals("child", stack[1].rule.id)
    }

    @Test
    fun anEmptyStackStaysEmpty() {
        // The user pressed back while the parent was saving: this used to crash on stack.last().
        assertEquals(emptyList<Draft>(), openFollowUp(emptyList(), parent, child))
    }

    @Test
    fun anotherEditorOnTopIsLeftAlone() {
        val other = listOf(Draft(Rule(id = "other"), null))
        assertSame(other, openFollowUp(other, parent, child))
    }
}
