// Compares a message with a rule's keywords or pattern. Pure logic, no Android APIs.
package com.wareply.app.rules

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException
import java.text.Normalizer
import java.util.Locale

internal object TextMatcher {
    internal fun acceptsIncomingText(text: CharSequence): Boolean =
        text.length in 1..Rule.MAX_MESSAGE && text.isNotBlank()

    fun keywords(trigger: String): List<String> =
        trigger.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun evaluate(pattern: String, message: String): MatchResult {
        if (pattern.isBlank() || pattern.length > Rule.MAX_TRIGGER) return MatchResult.INVALID
        return try {
            val regex = Pattern.compile(pattern)
            if (message.length > Rule.MAX_MESSAGE) return MatchResult.NO_MATCH
            if (bounded(message, false) { regex.matcher(it).find() }) MatchResult.MATCH else MatchResult.NO_MATCH
        } catch (_: PatternSyntaxException) {
            MatchResult.INVALID
        }
    }

    /**
     * Runs a user pattern against [input] with a work budget. A pattern such as `(a+)+$` can take
     * longer than the age of the universe on a long message, and `(a|b)*` can overflow the stack;
     * either would freeze the editor's live test or stop the reply service. Both count as no match.
     */
    internal fun <T> bounded(input: String, fallback: T, block: (CharSequence) -> T): T = try {
        block(BudgetedText(input, intArrayOf(REGEX_BUDGET)))
    } catch (_: RegexBudgetExceeded) {
        fallback
    } catch (_: StackOverflowError) {
        fallback
    }

    /**
     * Character reads a pattern may make. Even `.*x` failing on every start of a 2,048-character
     * message needs about two million, so real patterns fit; a runaway one stops within tens of ms.
     */
    internal const val REGEX_BUDGET = 4_000_000

    private class RegexBudgetExceeded : RuntimeException(null, null, false, false)

    /** Counts every character the regex engine reads; the shared counter spans sub-sequences too. */
    private class BudgetedText(private val text: String, private val left: IntArray) : CharSequence {
        override val length: Int get() = text.length
        override fun get(index: Int): Char {
            if (--left[0] < 0) throw RegexBudgetExceeded()
            return text[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = BudgetedText(text.substring(startIndex, endIndex), left)
        override fun toString(): String = text
    }

    /** Lower case, no accents, single spaces: capitals, accents and spacing don't matter. */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase(Locale.ROOT)
            .trim()
            .replace(WHITESPACE, " ")

    fun matchesText(rule: Rule, body: String): MatchResult {
        if (body.length > Rule.MAX_MESSAGE) return MatchResult.NO_MATCH
        if (rule.kind != TriggerKind.TEXT) return MatchResult.MATCH
        if (rule.matchType == MatchType.REGEX) return evaluate(rule.trigger, body)
        val words = keywords(rule.trigger).map(::normalize).filter { it.isNotEmpty() }
        if (words.isEmpty()) return MatchResult.INVALID
        val text = normalize(body)
        val hit = words.any { word ->
            when (rule.matchType) {
                MatchType.EXACT -> text == word
                MatchType.STARTS_WITH -> text.startsWith(word)
                MatchType.ENDS_WITH -> text.endsWith(word)
                MatchType.WILDCARD -> wildcard(word, text)
                MatchType.SIMILAR -> similarity(word, text) >= rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY)
                MatchType.CONTAINS, MatchType.REGEX -> text.contains(word)
            }
        }
        return if (hit) MatchResult.MATCH else MatchResult.NO_MATCH
    }

    /**
     * For a "similar" rule, how close [body] comes to its nearest keyword (0 to 100), so the
     * editor can show why a test message did or didn't match. Null for every other rule.
     */
    fun closestSimilarity(rule: Rule, body: String): Int? {
        if (rule.kind != TriggerKind.TEXT || rule.matchType != MatchType.SIMILAR || body.length > Rule.MAX_MESSAGE) return null
        val text = normalize(body)
        return keywords(rule.trigger).map(::normalize).filter { it.isNotEmpty() }.maxOfOrNull { similarity(it, text) }
    }

    /** Whether [text] fits [pattern] as a whole, where each * stands for any text, even none. */
    internal fun wildcard(pattern: String, text: String): Boolean {
        val parts = pattern.split('*')
        if (parts.size == 1) return text == pattern
        if (!text.startsWith(parts.first())) return false
        var from = parts.first().length
        for (part in parts.subList(1, parts.size - 1)) {
            val at = text.indexOf(part, from)
            if (at < 0) return false
            from = at + part.length
        }
        val last = parts.last()
        return text.length - last.length >= from && text.endsWith(last)
    }

    /**
     * How alike two texts are, from 0 to 100: 100 minus the share of single-letter edits
     * (Levenshtein distance) needed to turn one into the other.
     */
    internal fun similarity(a: String, b: String): Int {
        val longest = maxOf(a.length, b.length)
        if (longest == 0) return 100
        // Each extra letter costs one edit, so very different lengths can skip the full count.
        if (minOf(a.length, b.length) * 2 < longest) return 100 * minOf(a.length, b.length) / longest
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return 100 - (100 * previous[b.length] + longest - 1) / longest
    }

    /** Text caught by the parentheses of a pattern rule, for {capture_1} to {capture_9}. */
    fun captures(rule: Rule, body: String): List<String> {
        if (rule.kind != TriggerKind.TEXT || rule.matchType != MatchType.REGEX || body.length > Rule.MAX_MESSAGE) return emptyList()
        return try {
            val pattern = Pattern.compile(rule.trigger)
            bounded(body, emptyList()) { text ->
                val matcher = pattern.matcher(text)
                if (!matcher.find()) {
                    emptyList()
                } else {
                    (1..minOf(matcher.groupCount(), Rule.MAX_CAPTURES)).map { matcher.group(it).orEmpty() }
                }
            }
        } catch (_: PatternSyntaxException) {
            emptyList()
        }
    }

    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val WHITESPACE = Regex("\\s+")
}
