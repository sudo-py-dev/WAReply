package com.wareply.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RuleSwitchSizeTest {
    private val card = File("src/main/java/com/wareply/app/ui/RuleCard.kt").readText()

    @Test fun `the rule switch is drawn smaller than the header switch`() {
        assertTrue(card.contains(".scale(RULE_SWITCH_SCALE)"))
        assertTrue(card.contains("RULE_SWITCH_SCALE = 0.75f"))
    }
}
