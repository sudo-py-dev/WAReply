package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StableChatIdTest {
    private fun direct(name: String, id: String? = null) = Conversation(group = false, title = null, sender = name, number = null, id = id)

    @Test fun `without an id the key is the same name-based key as before`() {
        assertEquals("d:Dana", direct("Dana").key)
        assertEquals("d:+12025550100", Conversation(false, null, "Dana", "+12025550100").key)
        assertEquals("g:Family", Conversation(true, "Family", "Dana", null).key)
        assertEquals(direct("Dana").legacyKey, direct("Dana").key)
    }

    @Test fun `with an id the key ignores the name`() {
        assertEquals(direct("Dana", "shortcut-1").key, direct("Dana Levi", "shortcut-1").key)
        assertNotEquals(direct("Dana", "shortcut-1").key, direct("Dana", "shortcut-2").key)
        assertEquals("d:Dana", direct("Dana", "shortcut-1").legacyKey)
    }

    @Test fun `two chats with the same name and different ids stay separate`() {
        val store = HistoryStore(FakePreferences())
        store.record("r1", direct("Sam", "a").key, 1000L)
        assertFalse(store.isNewChat(direct("Sam", "a").key))
        assertTrue(store.isNewChat(direct("Sam", "b").key))
        assertNull(store.lastReply("r1", direct("Sam", "b").key))
    }

    @Test fun `a rename keeps greet-once, pauses and the last turn`() {
        val store = HistoryStore(FakePreferences())
        val before = direct("Dana")
        store.record("r1", before.key, 1000L, once = true)
        store.record("r2", before.key, 2000L)
        val after = direct("Dana Levi", "shortcut-1")
        assertTrue(store.isNewChat(after.key))
        assertTrue(store.moveChat(after.legacyKey.replace("Dana Levi", "Dana"), after.key))
        assertFalse(store.isNewChat(after.key))
        assertEquals(1000L, store.lastReply("r1", after.key))
        assertEquals(2000L, store.lastReply("r2", after.key))
        assertTrue(store.answeredOnce("r1", after.key))
        assertEquals("r2" to 2000L, store.lastRule(after.key))
        // Later renames use the id, so nothing is lost again.
        assertEquals(after.key, direct("Dana L.", "shortcut-1").key)
        // The old name-based entries are gone: a different "Dana" chat starts fresh.
        assertTrue(store.isNewChat(before.key))
    }

    @Test fun `moving does nothing when nothing was saved and never overwrites newer entries`() {
        val store = HistoryStore(FakePreferences())
        assertFalse(store.moveChat("d:Nobody", "i:x"))
        store.record("r1", "d:Dana", 1000L)
        store.record("r1", "i:x", 5000L)
        assertTrue(store.moveChat("d:Dana", "i:x"))
        assertEquals(5000L, store.lastReply("r1", "i:x"))
        assertFalse(store.moveChat("d:Dana", "i:x"))
    }

    @Test fun `an opt-out follows a rename and stays one entry`() {
        val chats = OptOuts(listOf("d:Dana", "d:Sam"))
        assertTrue(chats.rename("d:Dana", "i:shortcut-1"))
        assertTrue("i:shortcut-1" in chats)
        assertFalse("d:Dana" in chats)
        assertTrue("d:Sam" in chats)
        assertFalse(chats.rename("d:Dana", "i:shortcut-1"))
        assertEquals(2, chats.size)
    }
}
