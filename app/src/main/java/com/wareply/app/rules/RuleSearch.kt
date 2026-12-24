// Searching and filtering the rule list. Pure logic, so it runs in plain unit tests.
package com.wareply.app.rules

import java.text.Normalizer
import java.util.Locale

object RuleSearch {
    /** Which rules the list shows by their own switch. */
    enum class Filter { ALL, ON, OFF }

    private val COMBINING_MARKS = Regex("\\p{M}+")

    /** Text folded for comparison, with the index in the original text each folded char came from. */
    private class Folded(val text: String, val origin: IntArray)

    /** Same folding as [TextMatcher.normalize], but it keeps track of where each char came from. */
    private fun fold(text: String): Folded {
        val out = StringBuilder()
        val origin = ArrayList<Int>()
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            val piece = text.substring(i, i + Character.charCount(codePoint))
            if (piece.isBlank()) {
                if (out.isNotEmpty() && out.last() != ' ') {
                    out.append(' ')
                    origin.add(i)
                }
            } else {
                val folded = Normalizer.normalize(piece, Normalizer.Form.NFD)
                    .replace(COMBINING_MARKS, "")
                    .lowercase(Locale.ROOT)
                for (c in folded) {
                    out.append(c)
                    origin.add(i)
                }
            }
            i += piece.length
        }
        return Folded(out.toString(), origin.toIntArray())
    }

    /**
     * Where [query] appears in [text], as ranges of the original text. Capitals, accents and extra
     * spaces don't matter. Empty when the query is blank or absent.
     */
    fun highlights(text: String, query: String): List<IntRange> {
        val needle = TextMatcher.normalize(query)
        if (needle.isEmpty() || text.isEmpty()) return emptyList()
        val folded = fold(text)
        val ranges = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val at = folded.text.indexOf(needle, from)
            if (at < 0) break
            val last = folded.origin[at + needle.length - 1]
            var end = last + Character.charCount(text.codePointAt(last))
            // Keep accents that follow the last matched letter inside the highlight.
            while (end < text.length && COMBINING_MARKS.matches(text.substring(end, end + Character.charCount(text.codePointAt(end))))) {
                end += Character.charCount(text.codePointAt(end))
            }
            ranges += folded.origin[at] until end
            from = at + needle.length
        }
        return ranges
    }

    /** True when the rule's own name, label, keywords or any reply contains [query]. A blank query matches. */
    fun matches(rule: Rule, query: String): Boolean {
        if (TextMatcher.normalize(query).isEmpty()) return true
        return (listOf(rule.name, rule.label, rule.trigger) + rule.replies).any { highlights(it, query).isNotEmpty() }
    }

    /** True when the rule or any follow-up below it matches [query]. */
    fun familyMatches(rules: List<Rule>, rule: Rule, query: String): Boolean {
        val family = RuleTree.family(rules, rule.id)
        return rules.any { it.id in family && matches(it, query) }
    }

    /** The top-level rules to show: their own switch passes [filter] and the rule or a follow-up matches [query]. */
    fun visible(rules: List<Rule>, query: String, filter: Filter): List<Rule> =
        rules.filter { !it.isFollowUp }.filter { rule ->
            val passes = when (filter) {
                Filter.ALL -> true
                Filter.ON -> rule.enabled
                Filter.OFF -> !rule.enabled
            }
            passes && familyMatches(rules, rule, query)
        }
}
