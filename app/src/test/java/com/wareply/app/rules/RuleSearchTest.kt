// Exercises rule search, highlighting and the on/off filter, without Android.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleSearchTest {
    private fun rule(
        id: String,
        name: String = "",
        trigger: String = "",
        vararg replies: String = arrayOf("ok"),
        enabled: Boolean = true,
        parent: String? = null,
    ) = Rule(id = id, name = name, trigger = trigger, replies = replies.toList(), enabled = enabled, parentId = parent)

    @Test fun blankQueryMatchesEverythingAndHighlightsNothing() {
        assertTrue(RuleSearch.matches(rule("a", name = "Hours"), ""))
        assertTrue(RuleSearch.matches(rule("a", name = "Hours"), "   "))
        assertEquals(emptyList<IntRange>(), RuleSearch.highlights("Opening hours", " "))
    }

    @Test fun searchChecksNameKeywordsAndEveryReply() {
        val r = rule("a", name = "Shop", trigger = "price, cost", replies = arrayOf("First", "Visit us on Main Street"))
        assertTrue(RuleSearch.matches(r, "shop"))
        assertTrue(RuleSearch.matches(r, "COST"))
        assertTrue(RuleSearch.matches(r, "main street"))
        assertFalse(RuleSearch.matches(r, "refund"))
    }

    @Test fun capitalsAccentsAndSpacingDontMatter() {
        assertEquals(listOf(0..3), RuleSearch.highlights("Café open", "CAFE"))
        assertEquals(listOf(0..12), RuleSearch.highlights("Main   Street", "main street"))
    }

    @Test fun highlightsCoverTheOriginalTextEvenWhenFoldingChangesLength() {
        // "é" written as e plus a combining accent is two chars in the original and one when folded.
        val text = "Cafe\u0301 hours"
        assertEquals(listOf(0..4), RuleSearch.highlights(text, "cafe"))
        assertEquals(listOf(6..10), RuleSearch.highlights(text, "hours"))
    }

    @Test fun everyOccurrenceIsHighlighted() {
        assertEquals(listOf(0..1, 3..4, 6..7), RuleSearch.highlights("ab ab ab", "ab"))
    }

    @Test fun filterUsesTheRulesOwnSwitch() {
        val rules = listOf(rule("a", name = "On rule"), rule("b", name = "Off rule", enabled = false))
        assertEquals(listOf("a", "b"), RuleSearch.visible(rules, "", RuleSearch.Filter.ALL).map { it.id })
        assertEquals(listOf("a"), RuleSearch.visible(rules, "", RuleSearch.Filter.ON).map { it.id })
        assertEquals(listOf("b"), RuleSearch.visible(rules, "", RuleSearch.Filter.OFF).map { it.id })
    }

    @Test fun aParentStaysVisibleWhenOnlyAFollowUpMatches() {
        val rules = listOf(
            rule("menu", name = "Menu", replies = arrayOf("1 for hours, 2 for map")),
            rule("hours", trigger = "1", replies = arrayOf("We open at nine"), parent = "menu"),
            rule("other", name = "Other"),
        )
        assertEquals(listOf("menu"), RuleSearch.visible(rules, "open at nine", RuleSearch.Filter.ALL).map { it.id })
        assertFalse(RuleSearch.matches(rules[0], "open at nine"))
        assertTrue(RuleSearch.familyMatches(rules, rules[0], "open at nine"))
    }

    @Test fun followUpsAreNeverListedOnTheirOwn() {
        val rules = listOf(rule("menu", name = "Menu"), rule("one", name = "Hours", parent = "menu"))
        assertEquals(listOf("menu"), RuleSearch.visible(rules, "", RuleSearch.Filter.ALL).map { it.id })
    }

    @Test fun orderIsKept() {
        val rules = listOf(rule("c", name = "x"), rule("a", name = "x"), rule("b", name = "x"))
        assertEquals(listOf("c", "a", "b"), RuleSearch.visible(rules, "x", RuleSearch.Filter.ALL).map { it.id })
    }
}
