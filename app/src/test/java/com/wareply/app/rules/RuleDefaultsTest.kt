package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleDefaultsTest {
    private val custom = Rule(
        id = "x", chats = ChatScope.ALL, contacts = ContactFilter.SAVED, only = listOf("Dan"),
        ignore = listOf("Spam"), delayMin = 5, delayMax = 15, cancelPending = true,
        name = "not a default", trigger = "secret", replies = listOf("hi"), webUrl = "https://example.com",
    )

    @Test fun `nothing stored gives plain defaults`() {
        val plain = RuleDefaults.decode(null)
        assertEquals(ChatScope.DIRECT, plain.chats)
        assertEquals(0, plain.delayMax)
        assertEquals(plain, RuleDefaults.decode(""))
        assertEquals(plain, RuleDefaults.decode("not json"))
        assertEquals(plain, RuleDefaults.decode("x".repeat(70_000)))
    }

    @Test fun `defaults survive a round trip and keep only their own fields`() {
        val back = RuleDefaults.decode(RuleDefaults.encode(custom))
        assertEquals(ChatScope.ALL, back.chats)
        assertEquals(ContactFilter.SAVED, back.contacts)
        assertEquals(listOf("Dan"), back.only)
        assertEquals(listOf("Spam"), back.ignore)
        assertEquals(5, back.delayMin)
        assertEquals(15, back.delayMax)
        assertTrue(back.cancelPending)
        assertEquals("", back.name)
        assertEquals("", back.trigger)
        assertEquals("", back.webUrl)
    }

    @Test fun `overdeep stored metadata falls back to safe defaults`() {
        val nested = "[".repeat(2_000) + "0" + "]".repeat(2_000)
        val stored = RuleDefaults.encode(custom).removeSuffix("}")
        assertEquals(RuleDefaults.decode(null), RuleDefaults.decode("""$stored,"metadata":$nested}"""))
        assertEquals(15, RuleDefaults.decode("""$stored,"metadata":[0]}""").delayMax)
    }

    @Test fun `applying fills a new rule and leaves its own text alone`() {
        val fresh = Rule(id = "n", name = "Mine", trigger = "price", replies = listOf("ok"))
        val made = RuleDefaults.apply(fresh, custom)
        assertEquals("Mine", made.name)
        assertEquals("price", made.trigger)
        assertEquals(listOf("ok"), made.replies)
        assertEquals("n", made.id)
        assertEquals(ChatScope.ALL, made.chats)
        assertEquals(listOf("Spam"), made.ignore)
        assertEquals(15, made.delayMax)
    }

    @Test fun `groups only never keeps a sender filter`() {
        val d = RuleDefaults.clean(custom.copy(chats = ChatScope.GROUPS))
        assertEquals(ContactFilter.EVERYONE, d.contacts)
    }

    @Test fun `stored values are limited`() {
        val big = RuleDefaults.clean(custom.copy(only = (1..200).map { "n$it" }, delayMin = 9999, delayMax = 99999))
        assertEquals(Rule.MAX_NAMES, big.only.size)
        assertEquals(Rule.MAX_DELAY, big.delayMax)
        assertTrue(big.delayMin <= big.delayMax)
    }
}
