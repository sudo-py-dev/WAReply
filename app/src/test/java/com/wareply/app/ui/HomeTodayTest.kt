package com.wareply.app.ui

import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTodayTest {
    @Test fun `search shows from six rules`() {
        assertFalse(showSearch(0))
        assertFalse(showSearch(5))
        assertTrue(showSearch(6))
    }

    @Test fun `the card shows the three newest entries`() {
        val log = (1..5).map { LogEntry(at = it.toLong(), chat = "c$it", outcome = Outcome.REPLIED) }
        assertEquals(listOf("c1", "c2", "c3"), todayEntries(log).map { it.chat })
    }

    @Test fun `missing button, pause and limit are highlighted`() {
        listOf(Outcome.NO_REPLY_BUTTON, Outcome.COOLDOWN, Outcome.RATE_LIMIT, Outcome.PARTIAL_REPLY).forEach { assertTrue(needsAttention(it)) }
        listOf(Outcome.REPLIED, Outcome.NO_RULE, Outcome.OPTED_OUT, Outcome.AUTOMATION_OFF).forEach { assertFalse(needsAttention(it)) }
    }
}
