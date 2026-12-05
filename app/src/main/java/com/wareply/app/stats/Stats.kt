// Reply statistics: counts per day and per rule. Never message text, names or numbers.
package com.wareply.app.stats

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class DayCount(val received: Int = 0, val replied: Int = 0)

/** Days are ISO dates (2026-12-03) in the phone's time zone. */
@Serializable
data class Stats(
    val since: String? = null,
    val days: Map<String, DayCount> = emptyMap(),
    val rules: Map<String, Int> = emptyMap(),
    val totalReplies: Int = 0,
) {
    fun day(date: LocalDate): DayCount = days[date.toString()] ?: DayCount()

    /** The last [count] days, oldest first, ending today, with zeros for quiet days. */
    fun lastDays(today: LocalDate, count: Int): List<Pair<LocalDate, DayCount>> =
        (count - 1 downTo 0).map { back -> today.minusDays(back.toLong()).let { it to day(it) } }

    fun received(today: LocalDate): Stats = bump(today) { it.copy(received = it.received.plusOne()) }

    fun replied(today: LocalDate, ruleId: String): Stats {
        val rules = (rules + (ruleId to (rules[ruleId] ?: 0).plusOne())).let { counts ->
            // Bounded, since counts of deleted rules stay behind: the least used are dropped.
            if (counts.size <= MAX_RULE_COUNTS) {
                counts
            } else {
                counts.entries.sortedByDescending { it.value }.take(MAX_RULE_COUNTS).associate { it.toPair() }
            }
        }
        return bump(today) { it.copy(replied = it.replied.plusOne()) }
            .copy(rules = rules, totalReplies = totalReplies.plusOne())
    }

    /**
     * A spreadsheet-friendly copy: one row per kept day, then replies per rule. [ruleName] turns a
     * rule id into the name the user knows; deleted rules keep their id.
     */
    fun toCsv(ruleName: (String) -> String?): String = buildString {
        append("date,received,replied\r\n")
        days.toSortedMap().forEach { (date, count) -> append("${cell(date)},${count.received},${count.replied}\r\n") }
        append("\r\nrule,replies\r\n")
        topRules().forEach { (id, count) -> append("${cell(ruleName(id) ?: id)},$count\r\n") }
    }

    /** Rule ids with the most replies first. */
    fun topRules(): List<Pair<String, Int>> = rules.entries.sortedByDescending { it.value }.map { it.toPair() }

    private fun bump(today: LocalDate, change: (DayCount) -> DayCount): Stats {
        val key = today.toString()
        val oldest = today.minusDays(KEEP_DAYS - 1L).toString()
        // ISO dates sort as text, so old days are dropped with a plain comparison.
        val kept = days.filterKeys { it in oldest..key }
        return copy(since = since ?: key, days = kept + (key to change(kept[key] ?: DayCount())))
    }

    companion object {
        const val KEEP_DAYS = 30
        const val MAX_RULE_COUNTS = 200

        /**
         * One CSV cell. Quotes are doubled, and text a spreadsheet would run as a formula
         * (=, +, -, @, tab) gets a leading apostrophe, since rule names are user text.
         */
        internal fun cell(text: String): String {
            val safe = if (text.firstOrNull()?.let { it in "=+-@\t\r" } == true) "'$text" else text
            return if (safe.any { it in ",\"\r\n" } || safe != text) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
        }

        /** Increments without overflow, for counts that run for years. */
        private fun Int.plusOne(): Int = if (this == Int.MAX_VALUE) this else this + 1
    }
}
