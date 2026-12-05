package com.wareply.app.ui

import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewRuleTest {
    @Test fun `a new rule is added at the end`() {
        val settings = RuleSettings(listOf(Rule(id = "a")), enabled = true)
        assertEquals(listOf("a", "b"), withNewRule(settings, Rule(id = "b"))?.rules?.map { it.id })
    }

    @Test fun `a duplicate id is refused`() {
        assertNull(withNewRule(RuleSettings(listOf(Rule(id = "a"))), Rule(id = "a")))
    }

    @Test fun `a full list is refused`() {
        val full = RuleSettings(List(Rule.MAX_RULES) { Rule(id = "r$it") })
        assertNull(withNewRule(full, Rule(id = "extra")))
    }

    @Test fun `undo removes the rule and keeps automation on while rules remain`() {
        val settings = RuleSettings(listOf(Rule(id = "a"), Rule(id = "b")), enabled = true)
        val undone = withoutNewRule(settings, "b")
        assertEquals(listOf("a"), undone.rules.map { it.id })
        assertTrue(undone.enabled)
    }

    @Test fun `undo of the only rule turns automation off`() {
        assertEquals(false, withoutNewRule(RuleSettings(listOf(Rule(id = "a")), enabled = true), "a").enabled)
    }

    @Test fun `a menu is added with its follow-ups and undo removes them all`() {
        val settings = RuleSettings(listOf(Rule(id = "a")), enabled = true)
        val menu = Rule(id = "m")
        val options = listOf(Rule(id = "m1", parentId = "m"), Rule(id = "m2", parentId = "m"))
        val added = withNewRule(settings, menu, options)!!
        assertEquals(listOf("a", "m", "m1", "m2"), added.rules.map { it.id })
        assertEquals(listOf("a"), withoutNewRule(added, "m").rules.map { it.id })
    }

    @Test fun `a menu that does not fit or reuses an id is refused`() {
        val nearlyFull = RuleSettings(List(Rule.MAX_RULES - 2) { Rule(id = "r$it") })
        val options = listOf(Rule(id = "m1", parentId = "m"), Rule(id = "m2", parentId = "m"))
        assertNull(withNewRule(nearlyFull, Rule(id = "m"), options))
        assertNull(withNewRule(RuleSettings(listOf(Rule(id = "m1"))), Rule(id = "m"), options))
        assertNull(withNewRule(RuleSettings(), Rule(id = "m"), listOf(Rule(id = "x"), Rule(id = "x"))))
    }

    @Test fun `the created notice follows automation`() {
        assertEquals(Notice.CREATED, createdNotice(true))
        assertEquals(Notice.CREATED_OFF, createdNotice(false))
    }
}
