package com.wareply.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RuleSwitchLabelTest {
    private val card = File("src/main/java/com/wareply/app/ui/RuleCard.kt").readText()

    @Test fun `the rule switch is announced as a turn off or turn on action`() {
        assertTrue(card.contains("R.string.rule_switch_turn_off"))
        assertTrue(card.contains("R.string.rule_switch_turn_on"))
        assertTrue(card.contains("contentDescription = switchLabel"))
    }

    @Test fun `the reorder handle is a touch target with move actions`() {
        assertTrue(card.contains("Modifier.size(UiSize.touchTarget)"))
        assertTrue(card.contains("customActions"))
    }
}
