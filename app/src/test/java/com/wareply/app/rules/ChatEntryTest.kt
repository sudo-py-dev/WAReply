package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatEntryTest {
    private fun direct(sender: String?, number: String? = null) = Conversation(group = false, title = null, sender = sender, number = number)

    @Test fun `a contact is kept as its name and number together`() {
        val entry = ChatEntry.compose(" Dana Levi ", "+972 50-123-4567")
        assertEquals("Dana Levi | +972501234567", entry)
        assertEquals("Dana Levi", ChatEntry.name(entry!!))
        assertEquals("+972501234567", ChatEntry.number(entry))
    }

    @Test fun `either part alone still works`() {
        assertEquals("Dana", ChatEntry.compose("Dana", "050-1234567"))
        assertEquals("+972501234567", ChatEntry.compose(null, "+972501234567"))
        assertNull(ChatEntry.compose(null, "050-1234567"))
        assertNull(ChatEntry.compose("x".repeat(200), null))
    }

    @Test fun `a combined entry fits the stored limit`() {
        val entry = ChatEntry.compose("N".repeat(Rule.MAX_NAME_ENTRY), "+972501234567")!!
        assertTrue(entry.length <= Rule.MAX_NAME_ENTRY)
        assertTrue(entry.endsWith("| +972501234567"))
    }

    @Test fun `old entries keep working`() {
        assertEquals("Dana", ChatEntry.name("Dana"))
        assertNull(ChatEntry.number("Dana"))
        assertEquals("+972501234567", ChatEntry.number("+972501234567"))
        assertEquals(listOf("Dana | not a number"), ChatEntry.parts("Dana | not a number"))
        assertTrue(ChatMatcher.listed(listOf("Dana"), direct("Dana")))
        assertTrue(ChatMatcher.listed(listOf("+972501234567"), direct("Someone", "+972501234567")))
    }

    @Test fun `a combined entry matches by the name or by the number`() {
        val entries = listOf("Dana | +972501234567")
        assertTrue(ChatMatcher.listed(entries, direct("Dana")))
        assertTrue(ChatMatcher.listed(entries, direct("+972 50-123-4567", "+972501234567")))
        assertFalse(ChatMatcher.listed(entries, direct("Noa", "+972509999999")))
    }
}
