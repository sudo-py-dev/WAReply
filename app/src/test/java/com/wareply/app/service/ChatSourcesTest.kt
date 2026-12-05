package com.wareply.app.service

import com.wareply.app.service.ChatPackages.Kind
import com.wareply.app.service.ChatPackages.Sources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSourcesTest {
    @Test fun `kinds are told apart`() {
        assertEquals(Kind.WHATSAPP, ChatPackages.kind("com.whatsapp"))
        assertEquals(Kind.BUSINESS, ChatPackages.kind("com.whatsapp.w4b"))
        assertEquals(Kind.CLONE, ChatPackages.kind("com.whatsapp.clone"))
        assertEquals(Kind.CLONE, ChatPackages.kind("com.whatsapp.w4b.dual"))
        assertNull(ChatPackages.kind("com.whatsappx"))
        assertNull(ChatPackages.kind(""))
    }

    @Test fun `default allows everything, as before`() {
        listOf("com.whatsapp", "com.whatsapp.w4b", "com.whatsapp.clone").forEach {
            assertTrue(ChatPackages.isAllowed(it, Sources.DEFAULT))
        }
        assertFalse(ChatPackages.isAllowed("org.other", Sources.DEFAULT))
    }

    @Test fun `each switch controls only its own kind`() {
        val onlyBusiness = Sources(whatsapp = false, business = true, clones = false)
        assertFalse(ChatPackages.isAllowed("com.whatsapp", onlyBusiness))
        assertTrue(ChatPackages.isAllowed("com.whatsapp.w4b", onlyBusiness))
        assertFalse(ChatPackages.isAllowed("com.whatsapp.clone", onlyBusiness))
        val noClones = Sources(clones = false)
        assertTrue(ChatPackages.isAllowed("com.whatsapp", noClones))
        assertFalse(ChatPackages.isAllowed("com.whatsapp.w4b.dual", noClones))
    }

    @Test fun `all off allows nothing`() {
        val none = Sources(false, false, false)
        assertEquals(0, none.enabledCount)
        assertFalse(ChatPackages.isAllowed("com.whatsapp", none))
    }

    @Test fun `stored value round trips`() {
        for (w in listOf(true, false)) {
            for (b in listOf(true, false)) {
                for (c in listOf(true, false)) {
                    val s = Sources(w, b, c)
                    assertEquals(s, Sources.decode(s.encode()))
                }
            }
        }
    }

    @Test fun `damaged stored value falls back to the default`() {
        listOf(null, "", "1", "11", "1111", "abc", "1 1", "\u0000\u0000\u0000", "1\uD800 ", "２１1").forEach {
            assertEquals(Sources.DEFAULT, Sources.decode(it))
        }
    }
}
