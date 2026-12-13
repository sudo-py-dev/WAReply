// Stored rules that only partly load must never be erased by the next save.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleStoreTest {
    private val rules = listOf(
        Rule(id = "a", trigger = "price", replies = listOf("It costs 10")),
        Rule(id = "b", trigger = "hours", replies = listOf("9 to 5")),
        Rule(id = "c", parentId = "a", trigger = "more", replies = listOf("Details")),
    )
    private val stored = RuleStore.encode(rules)

    @Test fun `an automation write updates other readers and invalidates queued work even after re-enabling`() {
        val preferences = FakePreferences()
        val ui = RuleStore(preferences)
        val automation = RuleStore(preferences)
        ui.saveRules(rules)
        ui.setEnabled(true)
        val (before, revision) = ui.snapshot()
        assertTrue(before.enabled)
        assertTrue(ui.deliverIfCurrent(revision) { true })

        automation.updateEnabled { !it }
        assertFalse(ui.read().enabled)
        assertFalse(ui.isCurrent(revision))
        assertFalse(ui.deliverIfCurrent(revision) { error("disabling must block the queued send") })
        automation.updateEnabled { !it }

        assertEquals(before, ui.read())
        assertFalse(ui.isCurrent(revision))
        assertFalse(ui.deliverIfCurrent(revision) { error("re-enabling must not revive the queued send") })
        assertEquals(ui.snapshot().second, RuleStore.changes.value)
    }

    @Test
    fun savedRulesLoadWholeAndNeedNoCopy() {
        val decoded = RuleStore.decodeStored(stored)
        assertEquals(rules, decoded.rules)
        assertFalse(decoded.lost)
        assertNull(RuleStore.toKeep(stored, decoded, alreadyKept = false))
    }

    @Test
    fun anEmptyStoreIsNotALoss() {
        for (empty in listOf("", "  ", "[]")) assertFalse(empty, RuleStore.decodeStored(empty).lost)
    }

    @Test
    fun oneRuleFromANewerVersionCostsOnlyThatRule() {
        // An older version meeting a match type it doesn't know yet, after a downgrade.
        val newer = stored.replaceFirst("\"id\":\"b\"", "\"id\":\"b\",\"matchType\":\"SOUNDS_LIKE\"")
        val decoded = RuleStore.decodeStored(newer)
        assertEquals(listOf("a", "c"), decoded.rules.map { it.id })
        assertTrue(decoded.lost)
        assertEquals(newer, RuleStore.toKeep(newer, decoded, alreadyKept = false))
    }

    @Test
    fun aDamagedRuleIsLeftOutNotGuessedAt() {
        val damaged = stored.replaceFirst("\"id\":\"b\"", "\"id\":\"b\",\"delayMin\":\"soon\"")
        assertEquals(listOf("a", "c"), RuleStore.decodeStored(damaged).rules.map { it.id })
        assertTrue(RuleStore.decodeStored(damaged).lost)
    }

    @Test
    fun unreadableTextIsKeptBeforeTheFirstSaveOnly() {
        for (broken in listOf(stored.dropLast(5), "not json", "{\"id\":\"a\"}", "[1,2,3]")) {
            val decoded = RuleStore.decodeStored(broken)
            assertTrue(broken, decoded.lost)
            assertEquals(broken, RuleStore.toKeep(broken, decoded, alreadyKept = false))
            // An earlier copy holds older rules nobody has recovered yet: it is never replaced.
            assertNull(RuleStore.toKeep(broken, decoded, alreadyKept = true))
        }
    }

    @Test
    fun rulesDroppedForBeingBrokenStillCountAsLost() {
        val orphan = RuleStore.encode(rules + Rule(id = "d", parentId = "missing", trigger = "x"))
        val decoded = RuleStore.decodeStored(orphan)
        assertEquals(rules, decoded.rules)
        assertTrue(decoded.lost)
    }
}
