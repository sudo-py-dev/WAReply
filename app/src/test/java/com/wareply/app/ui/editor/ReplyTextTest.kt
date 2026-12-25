// Inserting a placeholder and wrapping formatting marks at the cursor of a reply.
package com.wareply.app.ui.editor

import com.wareply.app.rules.Rule
import com.wareply.app.ui.components.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplyTextTest {
    private fun at(text: String, cursor: Int = text.length) = ReplyEdit(text, cursor, cursor)

    @Test
    fun insertAddsASpaceOnlyWhenNeeded() {
        assertEquals(at("{name}"), ReplyText.insert(at(""), "{name}"))
        assertEquals(at("Hi {name}"), ReplyText.insert(at("Hi"), "{name}"))
        assertEquals(at("Hi {name}"), ReplyText.insert(at("Hi "), "{name}"))
        assertEquals(at("Hi\n{name}"), ReplyText.insert(at("Hi\n"), "{name}"))
    }

    @Test
    fun insertGoesAtTheCursorAndReplacesTheSelection() {
        assertEquals(ReplyEdit("{name}, hi", 6, 6), ReplyText.insert(at(", hi", 0), "{name}"))
        assertEquals(ReplyEdit("Hi {name}!", 9, 9), ReplyText.insert(ReplyEdit("Hi you!", 3, 6), "{name}"))
    }

    @Test
    fun insertRefusesToGrowPastTheReplyLimit() {
        val almostFull = "x".repeat(Rule.MAX_REPLY - "{name}".length)
        val endsInSpace = almostFull.dropLast(1) + " "
        assertEquals("exactly at the limit is fine", Rule.MAX_REPLY, ReplyText.insert(at(endsInSpace), "{name}")?.text?.length)
        assertNull(ReplyText.insert(at(almostFull), "{name}"))
    }

    @Test
    fun wrapKeepsTheWrappedTextSelected() {
        assertEquals(ReplyEdit("Hi *there*", 4, 9), ReplyText.wrap(ReplyEdit("Hi there", 3, 8), Format.BOLD))
        assertEquals(ReplyEdit("```code```", 3, 7), ReplyText.wrap(ReplyEdit("code", 0, 4), Format.MONO))
    }

    @Test
    fun wrapWithNoSelectionLeavesTheCursorBetweenTheMarks() {
        assertEquals(ReplyEdit("Hi __", 4, 4), ReplyText.wrap(at("Hi "), Format.ITALIC))
    }

    @Test
    fun aBackwardsOrOutOfRangeSelectionIsPutInOrder() {
        assertEquals(ReplyEdit("~ab~", 1, 3), ReplyText.wrap(ReplyEdit("ab", 9, 0), Format.STRIKE))
    }

    @Test
    fun wrapRefusesToGrowPastTheReplyLimit() {
        assertNull(ReplyText.wrap(at("x".repeat(Rule.MAX_REPLY - 1)), Format.BOLD))
    }
}
