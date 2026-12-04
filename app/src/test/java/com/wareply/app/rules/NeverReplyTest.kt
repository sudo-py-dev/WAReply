package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeverReplyTest {
    @Test fun `entries are split, cleaned and limited`() {
        assertEquals(listOf("reacted*", "ok"), NeverReply.parse(" Reacted* ,\nOK\n,, ok "))
        assertEquals(emptyList<String>(), NeverReply.parse("  ,\n "))
        assertEquals(NeverReply.MAX_ENTRIES, NeverReply.parse((1..50).joinToString(",") { "w$it" }).size)
        assertEquals(NeverReply.MAX_ENTRY, NeverReply.parse("a".repeat(500)).single().length)
    }

    @Test fun `wildcards match the whole message`() {
        val entries = NeverReply.parse("Reacted*, *liked a message, stop")
        assertTrue(NeverReply.matches(entries, "Reacted \uD83D\uDC4D to your message"))
        assertTrue(NeverReply.matches(entries, "Dan liked a message"))
        assertTrue(NeverReply.matches(entries, "  STOP "))
        assertFalse(NeverReply.matches(entries, "please stop by"))
        assertFalse(NeverReply.matches(entries, "hello"))
    }

    @Test fun `saved phrases preserve commas and display text while matching ignores case`() {
        val entries = NeverReply.decode(NeverReply.encode(listOf("Thanks, Dana", "thanks, dana", "  OK  ")))
        assertEquals(listOf("Thanks, Dana", "OK"), entries)
        assertTrue(NeverReply.matches(entries, "THANKS, DANA"))
        assertFalse(NeverReply.matches(entries, "Thanks"))
        assertFalse(NeverReply.matches(entries, "Dana"))
        assertEquals(emptyList<String>(), NeverReply.decode("invalid"))
    }

    @Test fun `accents and case do not matter`() {
        assertTrue(NeverReply.matches(NeverReply.parse("caf\u00e9*"), "CAFE open?"))
    }

    @Test fun `an empty filter matches nothing`() {
        assertFalse(NeverReply.matches(emptyList(), ""))
        assertFalse(NeverReply.matches(emptyList(), "anything"))
    }
}
