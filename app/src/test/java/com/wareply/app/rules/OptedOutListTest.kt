package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OptedOutListTest {
    @Test fun `labels and dates survive storage and the latest comes first`() {
        val chats = OptOuts()
        chats.add("d:Dana", "Dana", 1000L)
        chats.add("g:Family", "Family", 2000L)
        val back = OptOuts.decode(chats.encoded())
        assertEquals(listOf(OptedOutChat("g:Family", "Family", 2000L), OptedOutChat("d:Dana", "Dana", 1000L)), back.entries())
    }

    @Test fun `the older one-key-per-line format still reads and shows a name`() {
        val old = OptOuts.decode("d:Dana\ng:Family\ni:abc")
        assertEquals(3, old.size)
        assertEquals(listOf("i:abc", "g:Family", "d:Dana"), old.entries().map { it.key })
        assertEquals(listOf("", "Family", "Dana"), old.entries().map { it.displayName })
        assertEquals(0L, old.entries().first().at)
    }

    @Test fun `removing one and clearing all work`() {
        val chats = OptOuts(listOf("a", "b", "c"))
        assertTrue(chats.remove("b"))
        assertFalse(chats.remove("b"))
        assertEquals(listOf("a", "c"), chats.toList())
        chats.clear()
        assertEquals(0, chats.size)
        assertEquals(0, OptOuts.decode(chats.encoded()).size)
    }

    @Test fun `a rename keeps the label and date`() {
        val chats = OptOuts()
        chats.add("d:Dana", "Dana", 5L)
        assertTrue(chats.rename("d:Dana", "i:1"))
        assertEquals(listOf(OptedOutChat("i:1", "Dana", 5L)), chats.entries())
    }

    @Test fun `labels cannot break the stored format`() {
        val chats = OptOuts()
        chats.add("d:x", "line\none\ttab", 1L)
        val back = OptOuts.decode(chats.encoded())
        assertEquals(1, back.size)
        assertEquals(1L, back.entries().single().at)
    }

    @Test fun `the listener reads the list fresh so a removal applies to the next notification`() {
        val listener = File("src/main/java/com/wareply/app/service/ReplyListener.kt").readText()
        assertFalse(listener.contains("optedOutChats"))
        assertTrue(listener.contains("prefs.optedOut()"))
        val screen = File("src/main/java/com/wareply/app/ui/OptedOutScreen.kt").readText()
        assertTrue(screen.contains("prefs.updateOptedOut { it.remove(chat.key) }"))
        val prefs = File("src/main/java/com/wareply/app/AppPrefs.kt").readText()
        assertTrue(prefs.contains("synchronized(OPT_OUT_LOCK)"))
    }
}
