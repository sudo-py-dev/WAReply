package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OptOutTest {
    @Test fun `the whole message must be the word`() {
        assertEquals(OptCommand.STOP, OptOut.command("Stop", "start", "  STOP "))
        assertEquals(OptCommand.RESUME, OptOut.command("stop", "Start", "start"))
        assertNull(OptOut.command("stop", "start", "please stop"))
        assertNull(OptOut.command("stop", "start", "stop it"))
        assertNull(OptOut.command("stop", "start", ""))
    }

    @Test fun `accents and case are ignored`() {
        assertEquals(OptCommand.STOP, OptOut.command("arr\u00eate", "go", "ARRETE"))
    }

    @Test fun `empty words never match`() {
        assertNull(OptOut.command("", "", "anything"))
        assertNull(OptOut.command("  ", "  ", " "))
        assertEquals(OptCommand.STOP, OptOut.command("stop", "", "stop"))
    }

    @Test fun `when both words are the same, resume wins`() {
        assertEquals(OptCommand.RESUME, OptOut.command("hi", "hi", "hi"))
    }

    @Test fun `chats can opt out and back in`() {
        val chats = OptOuts()
        assertFalse("a" in chats)
        chats.add("a")
        assertTrue("a" in chats)
        chats.remove("a")
        assertFalse("a" in chats)
    }

    @Test fun `earlier opt outs survive adding more than the old storage limit`() {
        val prefs = FakePreferences()
        val store = OptOutStore(prefs)
        repeat(510) { store.stop("c$it", "", it.toLong()) }
        assertEquals(510, OptOutStore(prefs).read().size)
        assertTrue(OptOutStore(prefs).contains("c0"))
        assertTrue(OptOutStore(prefs).contains("c509"))
    }

    @Test fun `the list survives storage and bad input`() {
        // The older format: one key per line, no labels or dates.
        val back = OptOuts.decode("a b\n+1555")
        assertEquals(listOf("a b", "+1555"), back.toList())
        assertEquals(0, OptOuts.decode("").size)
        assertEquals(0, OptOuts.decode("x".repeat(500)).size)
    }
}
