package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OptedOutListTest {
    @Test fun `labels and dates survive storage and the latest comes first`() {
        val prefs = FakePreferences()
        val store = OptOutStore(prefs)
        assertTrue(store.stop("d:Dana", "Dana", 1000L))
        assertTrue(store.stop("g:Family", "Family", 2000L))
        val back = OptOutStore(prefs).read()
        assertEquals(listOf(OptedOutChat("g:Family", "Family", 2000L), OptedOutChat("d:Dana", "Dana", 1000L)), back.entries())
        OptOutStore(prefs).resume("d:Dana")
        assertFalse(OptOutStore(prefs).contains("d:Dana"))
    }

    @Test fun `an entry without a label can display the name in its key`() {
        val store = OptOutStore(FakePreferences())
        store.stop("d:Dana", "", 1000L)
        store.stop("g:Family", "", 2000L)
        store.stop("i:abc", "", 3000L)
        assertEquals(listOf("", "Family", "Dana"), store.read().entries().map { it.displayName })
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
