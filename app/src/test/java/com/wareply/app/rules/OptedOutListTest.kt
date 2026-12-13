package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OptedOutListTest {
    @Test fun `labels and dates survive storage and the latest comes first`() {
        val prefs = FakePreferences()
        prefs.edit().putString("opted_out_chats", "d:Dana\t1000\tDana\ng:Family\t2000\tFamily").apply()
        val back = OptOutStore(prefs).read()
        assertEquals(listOf(OptedOutChat("g:Family", "Family", 2000L), OptedOutChat("d:Dana", "Dana", 1000L)), back.entries())
        OptOutStore(prefs).resume("d:Dana")
        assertFalse(OptOutStore(prefs).contains("d:Dana"))
    }

    @Test fun `the older one-key-per-line format still reads and shows a name`() {
        val old = OptOuts.decode("d:Dana\ng:Family\ni:abc")
        assertEquals(3, old.size)
        assertEquals(listOf("i:abc", "g:Family", "d:Dana"), old.entries().map { it.key })
        assertEquals(listOf("", "Family", "Dana"), old.entries().map { it.displayName })
        assertEquals(0L, old.entries().first().at)
    }

    @Test fun `removing one and clearing all work`() {
        val store = OptOutStore(FakePreferences())
        store.stop("a", "", 1L)
        store.stop("b", "", 2L)
        store.stop("c", "", 3L)
        assertTrue(store.update { it.remove("b") })
        assertFalse(store.update { it.remove("b") })
        assertEquals(listOf("a", "c"), store.read().toList())
        store.update { it.clear() }
        assertEquals(0, store.read().size)
    }

    @Test fun `labels cannot break the stored format`() {
        val store = OptOutStore(FakePreferences())
        store.stop("d:x\t\ny", "line\none\ttab", 1L)
        val back = store.read()
        assertEquals(1, back.size)
        assertEquals(1L, back.entries().single().at)
        assertTrue(store.contains("d:x\t\ny"))
    }
}
