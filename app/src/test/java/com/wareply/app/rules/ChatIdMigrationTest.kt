package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatIdMigrationTest {
    private fun chat(name: String, id: String, app: String? = "WHATSAPP") =
        Conversation(group = false, title = null, sender = name, number = null, app = app, id = id)

    @Test fun `the same id from two apps gives separate keys`() {
        val personal = chat("Sam", "123@s.whatsapp.net", "WHATSAPP")
        val business = chat("Sam", "123@s.whatsapp.net", "WHATSAPP_BUSINESS")
        assertNotEquals(personal.key, business.key)
        assertEquals(personal.key, chat("Sam Levi", "123@s.whatsapp.net", "WHATSAPP").key)
    }

    @Test fun `copying an opt-out keeps the old entry`() {
        val chats = OptOuts()
        chats.add("d:Sam", "Sam", 7L)
        assertTrue(chats.copy("d:Sam", "i:WHATSAPP/a"))
        assertEquals(setOf("d:Sam", "i:WHATSAPP/a"), chats.toList().toSet())
    }

    @Test fun `two chats with one name both stay opted out after migration`() {
        val chats = OptOuts()
        val first = chat("Sam", "a")
        val second = chat("Sam", "b")
        chats.add(first.legacyKey, "Sam", 7L)
        chats.copy(first.legacyKey, first.key)
        chats.copy(second.legacyKey, second.key)
        assertTrue(first.key in chats.toList())
        assertTrue(second.key in chats.toList())
        // The user removes the one that did not ask to opt out; the other stays.
        chats.remove(second.key)
        assertTrue(first.key in chats.toList())
        assertFalse(second.key in chats.toList())
    }

    @Test fun `copy does nothing without an old entry or over an existing one`() {
        val chats = OptOuts()
        assertFalse(chats.copy("d:Nobody", "i:/x"))
        chats.add("d:Sam", "Sam", 1L)
        chats.add("i:/x", "Sam", 2L)
        assertFalse(chats.copy("d:Sam", "i:/x"))
        assertEquals(2L, chats.entries().first { it.key == "i:/x" }.at)
    }

    @Test fun `the id shape never contains the id`() {
        assertEquals("phone-jid", ChatIdShape.of("972501234567@s.whatsapp.net"))
        assertEquals("lid", ChatIdShape.of("12345@lid"))
        assertEquals("group-jid", ChatIdShape.of("1203630@g.us"))
        assertEquals("other", ChatIdShape.of("shortcut-1"))
        assertFalse(ChatIdShape.of("972501234567@s.whatsapp.net").contains("9725"))
    }
}
