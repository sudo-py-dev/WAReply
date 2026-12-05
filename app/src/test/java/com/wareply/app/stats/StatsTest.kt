// Checks daily counts, the 30-day window, per-rule counts and recovery from bad stored data.
package com.wareply.app.stats

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private val today = LocalDate.of(2026, 12, 3)

    @Test fun countsPerDayAndKeepsTheStartDate() {
        val stats = Stats().received(today.minusDays(1)).received(today).received(today).replied(today, "a")
        assertEquals(DayCount(received = 2, replied = 1), stats.day(today))
        assertEquals(DayCount(received = 1), stats.day(today.minusDays(1)))
        assertEquals("2026-12-02", stats.since)
        assertEquals(1, stats.totalReplies)
    }

    @Test fun lastDaysFillsQuietDaysOldestFirst() {
        val days = Stats().replied(today, "a").lastDays(today, 7)
        assertEquals(7, days.size)
        assertEquals(today.minusDays(6), days.first().first)
        assertEquals(today, days.last().first)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1), days.map { it.second.replied })
    }

    @Test fun dropsDaysOlderThanTheWindowButKeepsTotals() {
        val old = Stats().replied(today.minusDays(40), "a")
        val now = old.replied(today, "a")
        assertEquals(setOf(today.toString()), now.days.keys)
        assertEquals(2, now.totalReplies)
        assertEquals(listOf("a" to 2), now.topRules())
    }

    @Test fun ruleCountsStayBounded() {
        var stats = Stats().replied(today, "busy").replied(today, "busy")
        repeat(Stats.MAX_RULE_COUNTS + 10) { stats = stats.replied(today, "r$it") }
        assertEquals(Stats.MAX_RULE_COUNTS, stats.rules.size)
        assertEquals("busy" to 2, stats.topRules().first())
    }

    @Test fun badStoredDataStartsOverOrIsClamped() {
        assertEquals(Stats(), StatsStore.decode(null))
        assertEquals(Stats(), StatsStore.decode("{broken"))
        val clamped = StatsStore.decode("""{"days":{"2026-12-03":{"received":-4,"replied":2}},"rules":{"a":-1},"totalReplies":-9}""")
        assertEquals(DayCount(0, 2), clamped.day(today))
        assertEquals(emptyMap<String, Int>(), clamped.rules)
        assertEquals(0, clamped.totalReplies)
    }

    @Test fun csvListsDaysThenRulesAndDefusesFormulas() {
        val day = LocalDate.of(2026, 12, 3)
        val stats = Stats().replied(day.minusDays(1), "gone").received(day).replied(day, "a").replied(day, "a")
        val csv = stats.toCsv { id -> if (id == "a") "=HYPERLINK(\"x\")" else null }
        assertEquals(
            "date,received,replied\r\n2026-12-02,0,1\r\n2026-12-03,1,2\r\n\r\nrule,replies\r\n" +
                "\"'=HYPERLINK(\"\"x\"\")\",2\r\ngone,1\r\n",
            csv,
        )
        assertEquals("\"a,b\"", Stats.cell("a,b"))
        assertEquals("plain", Stats.cell("plain"))
    }

    @Test fun csvDefusesEveryFormulaStartAndKeepsRowsIntact() {
        assertEquals("\"'+1+2\"", Stats.cell("+1+2"))
        assertEquals("\"'-2+3\"", Stats.cell("-2+3"))
        assertEquals("\"'@SUM(A1)\"", Stats.cell("@SUM(A1)"))
        assertEquals("\"'\t=1\"", Stats.cell("\t=1"))
        assertEquals("\"'=cmd|'/c calc'!A0\"", Stats.cell("=cmd|'/c calc'!A0"))
        assertEquals("\"a\"\"b\"", Stats.cell("a\"b"))
        assertEquals("\"two\nlines\"", Stats.cell("two\nlines"))
        assertEquals("שלום", Stats.cell("שלום"))
        assertEquals("", Stats.cell(""))
    }
}
