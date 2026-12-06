// Rules that combined a chat list with a sender setting are turned off for review, once, and never answer more people silently.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhoReviewTest {
    private val both = Rule(id = "both", trigger = "hi", replies = listOf("yo"), contacts = ContactFilter.SAVED, only = listOf("Dana"))
    private val listOnly = Rule(id = "list", trigger = "hi", replies = listOf("yo"), only = listOf("Dana"))
    private val senderOnly = Rule(id = "sender", trigger = "hi", replies = listOf("yo"), contacts = ContactFilter.UNKNOWN)
    private val groups = both.copy(id = "groups", chats = ChatScope.GROUPS)

    @Test fun `only rules that used both the list and the sender setting change`() {
        assertTrue(WhoReview.changed(both))
        assertTrue(WhoReview.changed(both.copy(contacts = ContactFilter.UNKNOWN, chats = ChatScope.ALL)))
        assertFalse(WhoReview.changed(listOnly))
        assertFalse(WhoReview.changed(senderOnly))
        // The sender setting never applied to groups, so a groups-only rule answers the same people as before.
        assertFalse(WhoReview.changed(groups))
    }

    @Test fun `a changed rule is turned off and marked, the others stay as they were`() {
        val marked = WhoReview.mark(listOf(both, listOnly, senderOnly, groups))
        assertEquals(both.copy(enabled = false, reviewWho = true), marked[0])
        assertEquals(listOf(listOnly, senderOnly, groups), marked.drop(1))
    }

    @Test fun `the stored rules are reviewed once on first read`() {
        val preferences = FakePreferences()
        preferences.edit().putString(RULES_KEY, RuleStore.encode(listOf(both, listOnly))).putBoolean("enabled", true).commit()
        val rules = RuleStore(preferences).read().rules
        assertEquals(listOf(both.copy(enabled = false, reviewWho = true), listOnly), rules)
        // Read again by a new store, as after a restart: the stored rules were rewritten once.
        assertEquals(rules, RuleStore(preferences).read().rules)
    }

    @Test fun `a rule set up both ways after the review is left alone`() {
        val preferences = FakePreferences()
        val store = RuleStore(preferences)
        assertTrue(store.read().rules.isEmpty())
        assertTrue(store.saveRules(listOf(both)) != null)
        assertEquals(listOf(both), RuleStore(preferences).read().rules)
    }

    @Test fun `stored rules that did not all load are not rewritten`() {
        val preferences = FakePreferences()
        val stored = "[" + RuleStore.encode(listOf(both)).removePrefix("[").removeSuffix("]") + ""","not a rule"]"""
        preferences.edit().putString(RULES_KEY, stored).commit()
        val rules = RuleStore(preferences).read().rules
        assertEquals(listOf(both), rules)
        assertEquals(stored, preferences.getString(RULES_KEY, null))
    }

    @Test fun `a version 1 backup is reviewed, a version 2 backup is not`() {
        val rule = """{"id":"both","trigger":"hi","replies":["yo"],"contacts":"SAVED","only":["Dana"]}"""
        val old = Backup.read("""{"app":"WAReply","version":1,"rules":[$rule]}""")!!
        assertFalse(old.single().enabled)
        assertTrue(old.single().reviewWho)
        val current = Backup.read("""{"app":"WAReply","version":2,"rules":[$rule]}""")!!
        assertTrue(current.single().enabled)
        assertFalse(current.single().reviewWho)
    }

    @Test fun `new backups are version 2 and round-trip the review mark`() {
        val text = Backup.export(listOf(both.copy(enabled = false, reviewWho = true)))
        assertTrue(text.contains("\"version\": 2"))
        assertEquals(listOf(both.copy(enabled = false, reviewWho = true)), Backup.read(text))
    }

    private companion object {
        const val RULES_KEY = "rules_v2"
    }
}
