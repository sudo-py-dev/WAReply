// First-message and once-per-chat marks outlive the pause history, so a busy phone never greets old chats again.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryMarksTest {
    private val day = 24L * 60 * 60 * 1000
    private val start = 1_000L * day

    @Test fun `marks survive far more chats than the pause history holds`() {
        val history = FakePreferences()
        val store = HistoryStore(history, FakePreferences())
        // Each reply writes two pause entries, so 1500 chats overflow the 2000-entry pause history.
        repeat(1500) { store.record("greet", "d:chat$it", start + it, once = true) }
        assertFalse(store.isNewChat("d:chat0"))
        assertTrue(store.answeredOnce("greet", "d:chat0"))
        // Trimmed before each write, so it may hold one reply's two entries over the limit.
        assertTrue(history.all.size <= 2002)
        // The pause history itself still drops its oldest entries.
        assertNull(store.lastReply("greet", "d:chat0"))
        assertEquals(start + 1499, store.lastReply("greet", "d:chat1499"))
    }

    @Test fun `past the cap the least recently seen chats lose their marks first`() {
        val store = HistoryStore(FakePreferences(), FakePreferences(), maxMarkChats = 3)
        store.record("r", "d:a", start, once = true)
        store.record("r", "d:b", start + 1)
        store.record("r", "d:c", start + 2)
        // "a" writes again a day later, so it is now more recent than "b".
        store.record("r", "d:a", start + day + 3)
        store.record("r", "d:d", start + day + 4)
        assertFalse(store.isNewChat("d:a"))
        assertTrue(store.answeredOnce("r", "d:a"))
        assertTrue(store.isNewChat("d:b"))
        assertFalse(store.isNewChat("d:c"))
        assertFalse(store.isNewChat("d:d"))
    }

    @Test fun `a chat's seen mark is rewritten at most once a day`() {
        val marks = FakePreferences()
        val store = HistoryStore(FakePreferences(), marks)
        store.record("r", "d:a", start)
        val stamp = { marks.all.entries.single { it.key.startsWith("seen:") }.value }
        store.record("r", "d:a", start + day - 1)
        assertEquals(start, stamp())
        store.record("r", "d:a", start + day)
        assertEquals(start + day, stamp())
    }

    @Test fun `marks kept with the pause history by older versions move over once`() {
        val history = FakePreferences()
        // Written as an older version did: everything in one file.
        HistoryStore(history).record("greet", "d:a", start, once = true)
        assertTrue(history.all.keys.any { it.startsWith("seen:") })
        val marks = FakePreferences()
        val store = HistoryStore(history, marks)
        assertFalse(store.isNewChat("d:a"))
        assertTrue(store.answeredOnce("greet", "d:a"))
        assertTrue(history.all.keys.none { it.startsWith("seen:") || it.startsWith("once:") })
        assertEquals(2, marks.all.size)
        assertEquals(start, store.lastReply("greet", "d:a"))
    }

    @Test fun `moving a chat to its id moves marks and pauses in both stores`() {
        val history = FakePreferences()
        val marks = FakePreferences()
        val store = HistoryStore(history, marks)
        store.record("greet", "d:Dana", start, once = true)
        assertTrue(store.moveChat("d:Dana", "i:com.whatsapp/1"))
        assertFalse(store.isNewChat("i:com.whatsapp/1"))
        assertTrue(store.answeredOnce("greet", "i:com.whatsapp/1"))
        assertEquals(start, store.lastReply("greet", "i:com.whatsapp/1"))
        assertEquals("greet" to start, store.lastRule("i:com.whatsapp/1"))
        assertTrue(store.isNewChat("d:Dana"))
    }

    @Test fun `the oldest chats are picked by their seen mark`() {
        val all = mapOf(
            "seen:a" to 10L, "once:r:a" to 1L,
            "seen:b" to 5L,
            "once:r:c" to 7L,
            "last:r:a" to 0L,
        )
        assertEquals(listOf("b"), MarkLimit.oldestChats(all, keep = 2))
        assertEquals(listOf("b", "c"), MarkLimit.oldestChats(all, keep = 1))
        assertEquals(emptyList<String>(), MarkLimit.oldestChats(all, keep = 3))
    }
}
