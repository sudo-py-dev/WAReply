package com.wareply.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Dual-app and app-cloning features rename the cloned app by adding a suffix, so the listener
// matches the whole com.whatsapp namespace instead of only the two store package names.
class ChatPackagesTest {
    @Test fun `stock WhatsApp and Business packages match`() {
        assertTrue(ChatPackages.isChat("com.whatsapp"))
        assertTrue(ChatPackages.isChat("com.whatsapp.w4b"))
    }

    @Test fun `renamed clones inside the namespace match`() {
        assertTrue(ChatPackages.isChat("com.whatsapp.clone"))
        assertTrue(ChatPackages.isChat("com.whatsapp.w4b.clone1"))
        assertTrue(ChatPackages.isChat("com.whatsapp.dual.apps"))
    }

    @Test fun `names outside the namespace are rejected`() {
        assertFalse(ChatPackages.isChat(""))
        assertFalse(ChatPackages.isChat("com.whatsappx"))
        assertFalse(ChatPackages.isChat("com.whatsap"))
        assertFalse(ChatPackages.isChat("com.whatsapp2"))
        assertFalse(ChatPackages.isChat("org.whatsapp"))
        assertFalse(ChatPackages.isChat("com.wareply.app"))
    }

    @Test fun `matching is strict about case and whitespace`() {
        assertFalse(ChatPackages.isChat("Com.whatsapp"))
        assertFalse(ChatPackages.isChat("COM.WHATSAPP"))
        assertFalse(ChatPackages.isChat(" com.whatsapp"))
        assertFalse(ChatPackages.isChat("com.whatsapp "))
        assertFalse(ChatPackages.isChat("com. whatsapp"))
    }

    @Test fun `malformed names never crash the check`() {
        assertFalse(ChatPackages.isChat("."))
        assertFalse(ChatPackages.isChat(".."))
        assertFalse(ChatPackages.isChat("\n"))
        assertTrue(ChatPackages.isChat("com.whatsapp." + "a".repeat(1000)))
    }
}
