// Which listed chats show on the Who page, and their avatar letters.
package com.wareply.app.ui.editor

import com.wareply.app.ui.components.icon
import com.wareply.app.ui.home.icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatListViewTest {
    private val names = listOf("Avi", "Bella", "Carmel", "Dana", "Eli", "Fadi", "Gal")

    @Test
    fun showsTheNewestFirstAndOnlyAPreview() {
        assertEquals(listOf("Gal", "Fadi", "Eli", "Dana", "Carmel"), ChatListView.visible(names, "", showAll = false))
        assertTrue(ChatListView.canExpand(names, ""))
    }

    @Test
    fun showAllShowsEveryEntry() {
        assertEquals(names.reversed(), ChatListView.visible(names, "", showAll = true))
    }

    @Test
    fun aQuerySearchesTheWholeListIgnoringCaseAndSpaces() {
        assertEquals(listOf("Eli", "Carmel", "Bella"), ChatListView.visible(names, "  EL ", showAll = false))
        assertFalse("filtering already shows every match", ChatListView.canExpand(names, "el"))
    }

    @Test
    fun aShortListHasNothingToExpand() {
        val few = names.take(ChatListView.PREVIEW)
        assertEquals(few.reversed(), ChatListView.visible(few, "", showAll = false))
        assertFalse(ChatListView.canExpand(few, ""))
        assertEquals(emptyList<String>(), ChatListView.visible(emptyList(), "x", showAll = false))
    }

    @Test
    fun avatarLetters() {
        assertEquals("D", ChatListView.initial(" dana"))
        assertEquals("א", ChatListView.initial("אשתי היקרה"))
        assertEquals("😀", ChatListView.initial("😀 Family"))
        assertNull("numbers get a phone icon", ChatListView.initial("+972501234567"))
        assertNull(ChatListView.initial("   "))
    }
}
