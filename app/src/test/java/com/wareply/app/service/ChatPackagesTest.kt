package com.wareply.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Dual-app and app-cloning features rename the cloned app by adding a suffix, so the listener
// matches the whole com.whatsapp namespace instead of only the two store package names.
class ChatPackagesTest {
    private fun isChat(packageName: String) = ChatPackages.kind(packageName) != null

    @Test fun `stock WhatsApp and Business packages match`() {
        assertTrue(isChat("com.whatsapp"))
        assertTrue(isChat("com.whatsapp.w4b"))
    }

    @Test fun `renamed clones inside the namespace match`() {
        assertTrue(isChat("com.whatsapp.clone"))
        assertTrue(isChat("com.whatsapp.w4b.clone1"))
        assertTrue(isChat("com.whatsapp.dual.apps"))
    }

    @Test fun `names outside the namespace are rejected`() {
        assertFalse(isChat(""))
        assertFalse(isChat("com.whatsappx"))
        assertFalse(isChat("com.whatsap"))
        assertFalse(isChat("com.whatsapp2"))
        assertFalse(isChat("org.whatsapp"))
        assertFalse(isChat("com.wareply.app"))
    }

    @Test fun `matching is strict about case and whitespace`() {
        assertFalse(isChat("Com.whatsapp"))
        assertFalse(isChat("COM.WHATSAPP"))
        assertFalse(isChat(" com.whatsapp"))
        assertFalse(isChat("com.whatsapp "))
        assertFalse(isChat("com. whatsapp"))
    }

    @Test fun `malformed names never crash the check`() {
        assertFalse(isChat("."))
        assertFalse(isChat(".."))
        assertFalse(isChat("\n"))
        assertTrue(isChat("com.whatsapp." + "a".repeat(1000)))
    }

    @Test fun `an app the user turned off is not answered`() {
        val noBusiness = ChatPackages.Sources(business = false)
        assertTrue(ChatPackages.isAnswered("com.whatsapp", null, fakeOnly = false, noBusiness))
        assertFalse(ChatPackages.isAnswered("com.whatsapp.w4b", null, fakeOnly = false, noBusiness))
        assertFalse(ChatPackages.isAnswered("org.other.chat", null, fakeOnly = false, ChatPackages.Sources.DEFAULT))
    }

    @Test fun `fake chat only never answers a real chat`() {
        assertTrue(ChatPackages.isAnswered("com.wareply.app", "com.wareply.app", fakeOnly = true, ChatPackages.Sources.DEFAULT))
        assertFalse(ChatPackages.isAnswered("com.whatsapp", "com.wareply.app", fakeOnly = true, ChatPackages.Sources.DEFAULT))
        assertTrue(ChatPackages.isAnswered("com.whatsapp", "com.wareply.app", fakeOnly = false, ChatPackages.Sources.DEFAULT))
    }

    @Test fun `a release build does not answer its own notifications`() {
        assertFalse(ChatPackages.isAnswered("com.wareply.app", null, fakeOnly = false, ChatPackages.Sources.DEFAULT))
    }
}
