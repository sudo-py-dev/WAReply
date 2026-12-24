package com.wareply.app.ui.home

import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.Rule
import com.wareply.app.rules.TriggerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleBadgesTest {
    @Test fun `any and first message have their own chips`() {
        assertEquals(TriggerChip.ANY, triggerInfo(Rule(id = "r", kind = TriggerKind.ANY)).chip)
        assertEquals(TriggerChip.FIRST, triggerInfo(Rule(id = "r", kind = TriggerKind.FIRST_MESSAGE)).chip)
    }

    @Test fun `a keyword chip shows the first keyword and how many more`() {
        val one = triggerInfo(Rule(id = "r", trigger = "price"))
        assertEquals(TriggerChip.KEYWORD, one.chip)
        assertEquals("price", one.keyword)
        assertEquals(0, one.more)
        val many = triggerInfo(Rule(id = "r", trigger = "price, cost\nfee"))
        assertEquals("price", many.keyword)
        assertEquals(2, many.more)
    }

    @Test fun `a pattern rule is not shown as a keyword`() {
        assertEquals(TriggerChip.PATTERN, triggerInfo(Rule(id = "r", trigger = "a.*b", matchType = MatchType.REGEX)).chip)
    }

    @Test fun `a plain rule has no badges`() {
        assertTrue(badgesOf(Rule(id = "r", trigger = "hi")).isEmpty())
    }

    @Test fun `extras show as badges in a fixed order`() {
        val rule = Rule(id = "r", trigger = "hi", chats = ChatScope.entries.first { it != ChatScope.DIRECT }, delayMax = 5, silent = true)
        assertEquals(listOf(RuleBadge.CHATS, RuleBadge.DELAY, RuleBadge.SILENT), badgesOf(rule))
    }
}
