// The quick follow-up form: what the person sends and the first reply, nothing else touched.
package com.wareply.app.ui

import com.wareply.app.rules.MatchType
import com.wareply.app.rules.Rule
import com.wareply.app.rules.TriggerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickFollowUpTest {
    @Test
    fun aNewFollowUpMatchesTheExactAnswerUnderItsParent() {
        val child = quickFollowUp("menu", null, "new", "  1 ", "Our prices are on the website")!!
        assertEquals("new", child.id)
        assertEquals("menu", child.parentId)
        assertEquals(TriggerKind.TEXT, child.kind)
        assertEquals(MatchType.EXACT, child.matchType)
        assertEquals("1", child.trigger)
        assertEquals(listOf("Our prices are on the website"), child.replies)
    }

    @Test
    fun editingKeepsEverythingTheFullEditorSet() {
        val existing = Rule(
            id = "old", parentId = "menu", trigger = "1", replies = listOf("first", "second"),
            delayMin = 7, delayMax = 9, followUpMinutes = 30,
        )
        val child = quickFollowUp("menu", existing, "unused", "2", "changed")!!
        assertEquals("old", child.id)
        assertEquals("2", child.trigger)
        assertEquals(listOf("changed", "second"), child.replies)
        assertEquals(7, child.delayMin)
        assertEquals(30, child.followUpMinutes)
    }

    @Test
    fun aMissingAnswerOrReplyIsRefused() {
        assertNull(quickFollowUp("menu", null, "new", " ", "reply"))
        assertNull(quickFollowUp("menu", null, "new", "1", "  "))
    }

    @Test
    fun anOverLongReplyIsCutToTheLimitLikeAnySavedRule() {
        val child = quickFollowUp("menu", null, "new", "1", "x".repeat(Rule.MAX_REPLY + 1))!!
        assertEquals(Rule.MAX_REPLY, child.replies.first().length)
    }
}
