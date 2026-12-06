package com.wareply.app.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OwnMessageTest {
    @Test fun `the owner is the sender only when the person keys match`() {
        assertTrue(OwnMessage.isOwn("me", "me"))
        assertFalse(OwnMessage.isOwn("dana", "me"))
    }

    @Test fun `a contact with the owner's name but no matching key is not the owner`() {
        // Same display name, different or missing keys: this is a contact and gets a reply.
        assertFalse(OwnMessage.isOwn(null, null))
        assertFalse(OwnMessage.isOwn("", ""))
        assertFalse(OwnMessage.isOwn("key-of-contact", null))
        assertFalse(OwnMessage.isOwn(null, "me"))
    }

    @Test fun `the listener no longer compares names`() {
        val listener = File("src/main/java/com/wareply/app/service/ReplyListener.kt").readText()
        assertFalse(listener.contains("name?.toString() == user?.toString()"))
        assertTrue(listener.contains("OwnMessage.isOwn(sender.key, style.user.key)"))
    }
}
