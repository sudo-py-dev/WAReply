// Chat ids per package, numbers read from ids, and the time limit on copying name-based opt-outs.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatIdRound3Test {
    private val day = 24L * 60 * 60 * 1000
    private val since = 1_000L * day

    private fun direct(name: String, id: String?, source: String? = "com.whatsapp", number: String? = null) =
        Conversation(group = false, title = null, sender = name, number = number, app = "WHATSAPP", id = id, source = source)

    // Keys

    @Test fun `two clones with the same id are two chats`() {
        val first = Conversation(false, null, "Sam", null, "CLONE", "1@s.whatsapp.net", source = "com.whatsapp.clone.one")
        val second = Conversation(false, null, "Sam", null, "CLONE", "1@s.whatsapp.net", source = "com.whatsapp.clone.two")
        assertNotEquals(first.key, second.key)
        assertEquals("i:com.whatsapp.clone.one/1@s.whatsapp.net", first.key)
    }

    @Test fun `without a package the kind still scopes the key`() {
        assertEquals("i:WHATSAPP/x", direct("Sam", "x", source = null).key)
    }

    @Test fun `a long package is hashed so the longest key still fits the opt-out list`() {
        val pkg = "com.whatsapp." + "a".repeat(200)
        val chat = direct("Sam", "x".repeat(Conversation.MAX_ID), source = pkg)
        assertTrue(chat.key.length <= OptOuts.MAX_KEY)
        assertFalse(chat.key.contains(pkg))
        assertEquals(chat.key, direct("Sam", "x".repeat(Conversation.MAX_ID), source = pkg).key)
        assertNotEquals(chat.key, direct("Sam", "x".repeat(Conversation.MAX_ID), source = pkg + "b").key)
        // The key survives being stored and read back.
        val prefs = FakePreferences()
        OptOutStore(prefs).stop(chat.key, "Sam", 1L)
        assertTrue(OptOutStore(prefs).contains(chat.key))
    }

    // Numbers from ids

    @Test fun `a phone id gives the sender's number`() {
        assertEquals("+972501234567", direct("Dana", "972501234567@s.whatsapp.net").idNumber)
        assertEquals(listOf("+972501234567"), direct("Dana", "972501234567@s.whatsapp.net").numbers)
    }

    @Test fun `hidden, group and other ids give no number`() {
        assertNull(direct("Dana", "12345@lid").idNumber)
        assertNull(direct("Dana", "shortcut-1").idNumber)
        assertNull(direct("Dana", null).idNumber)
        assertNull(Conversation(true, "Family", "Dana", null, id = "972501234567@s.whatsapp.net").idNumber)
        assertNull(direct("Dana", "0501234567@s.whatsapp.net").idNumber)
    }

    @Test fun `numbers are listed once each`() {
        val chat = direct("+972 50-123-4567", "972501234567@s.whatsapp.net", number = "+972501234567")
        assertEquals(listOf("+972501234567"), chat.numbers)
    }

    @Test fun `a picked contact matches by the number in the chat id even after a rename`() {
        val entry = ChatEntry.compose("Dana Levi", "+972501234567")!!
        val renamed = direct("Dana (work)", "972501234567@s.whatsapp.net")
        assertTrue(RuleEngine.listed(listOf(entry), renamed))
        assertTrue(RuleEngine.listed(listOf("+972501234567"), renamed))
        assertTrue(RuleEngine.listed(listOf("+972*"), renamed))
        assertFalse(RuleEngine.listed(listOf("+972501234568"), renamed))
        assertFalse(RuleEngine.listed(listOf("+972501234567"), direct("Dana (work)", "12345@lid")))
    }

    @Test fun `the number from the id does not change the name-based key`() {
        assertEquals("d:Dana", direct("Dana", "972501234567@s.whatsapp.net").legacyKey)
    }

    @Test fun `the sender setting still tells saved contacts by their name`() {
        val saved = direct("Dana", "972501234567@s.whatsapp.net")
        assertTrue(RuleEngine.isSavedContact(saved))
        assertFalse(RuleEngine.isSavedContact(direct("~Dana", "972501234567@s.whatsapp.net")))
    }

    // Opt-out copy window

    @Test fun `an opt-out made before ids is copied once inside the window`() {
        val chats = OptOuts().apply { add("d:Sam", "Sam", since - day) }
        val chat = direct("Sam", "a")
        assertTrue(ChatIdMigration.copyOptOut(chats, chat, since, since + day))
        assertTrue(chat.key in chats)
        assertTrue("d:Sam" in chats)
        assertFalse(ChatIdMigration.copyOptOut(chats, chat, since, since + 2 * day))
    }

    @Test fun `an opt-out with an unknown date counts as older`() {
        val chats = OptOuts(listOf("d:Sam"))
        assertTrue(ChatIdMigration.copyOptOut(chats, direct("Sam", "a"), since, since))
    }

    @Test fun `a new chat with the same name after the window starts out not opted out`() {
        val chats = OptOuts().apply { add("d:Sam", "Sam", since - day) }
        val later = direct("Sam", "someone-else")
        assertFalse(ChatIdMigration.copyOptOut(chats, later, since, since + ChatIdMigration.WINDOW_MS))
        assertFalse(later.key in chats)
        // The name-based entry stays for chats that never get an id.
        assertTrue("d:Sam" in chats)
    }

    @Test fun `an opt-out made after ids came into use is never copied by name`() {
        val chats = OptOuts().apply { add("d:Sam", "Sam", since + day) }
        assertFalse(ChatIdMigration.copyOptOut(chats, direct("Sam", "a"), since, since + 2 * day))
    }

    @Test fun `nothing is copied without an id, without a start time, or with a clock behind it`() {
        val chats = OptOuts().apply { add("d:Sam", "Sam", 1L) }
        assertFalse(ChatIdMigration.copyOptOut(chats, direct("Sam", null), since, since + day))
        assertFalse(ChatIdMigration.copyOptOut(chats, direct("Sam", "a"), 0L, since))
        assertFalse(ChatIdMigration.copyOptOut(chats, direct("Sam", "a"), since, since - 1))
        assertEquals(1, chats.size)
    }

    // Picked contacts

    @Test fun `the contacts app's normalized number comes first`() {
        assertEquals("+972501234567", ChatEntry.bestNumber("+972501234567", "050-123-4567") { error("not needed") })
    }

    @Test fun `a saved international number is used as it is`() {
        assertEquals("+12025550100", ChatEntry.bestNumber(null, "+1 (202) 555-0100") { error("not needed") })
    }

    @Test fun `a local number gets the country code`() {
        val israel = { raw: String -> if (raw == "050-123-4567") "+972501234567" else null }
        assertEquals("+972501234567", ChatEntry.bestNumber(null, "050-123-4567", israel))
        assertEquals("Dana | +972501234567", ChatEntry.compose("Dana", ChatEntry.bestNumber(null, "050-123-4567", israel)))
    }

    @Test fun `without a usable number only the name is kept`() {
        assertNull(ChatEntry.bestNumber(null, "050-123-4567") { null })
        assertNull(ChatEntry.bestNumber(null, null) { error("not needed") })
        assertNull(ChatEntry.bestNumber("", "  ") { error("not needed") })
        assertNull(ChatEntry.bestNumber(null, "050") { "not a number" })
        assertEquals("Dana", ChatEntry.compose("Dana", ChatEntry.bestNumber(null, "050-123-4567") { null }))
    }
}
