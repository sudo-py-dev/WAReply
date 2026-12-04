package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupStepsTest {
    @Test fun `a new install has every step to do`() {
        assertEquals(listOf(SetupStep.ACCESS, SetupStep.RULE, SetupStep.TURN_ON), SetupSteps.pending(false, 0, false))
    }

    @Test fun `nothing is pending once set up`() {
        assertTrue(SetupSteps.pending(true, 2, true).isEmpty())
    }

    @Test fun `each step clears on its own`() {
        assertEquals(listOf(SetupStep.RULE, SetupStep.TURN_ON), SetupSteps.pending(true, 0, false))
        assertEquals(listOf(SetupStep.TURN_ON), SetupSteps.pending(true, 1, false))
        assertTrue(SetupSteps.isDone(SetupStep.ACCESS, true, 0, false))
        assertFalse(SetupSteps.isDone(SetupStep.RULE, true, 0, false))
    }

    @Test fun `turning on waits for the first rule`() {
        assertFalse(SetupSteps.canStart(SetupStep.TURN_ON, true, 0, false))
        assertTrue(SetupSteps.canStart(SetupStep.TURN_ON, true, 1, false))
        assertTrue(SetupSteps.canStart(SetupStep.TURN_ON, false, 1, false))
    }

    @Test fun `a step that is done cannot be tapped`() {
        assertFalse(SetupSteps.canStart(SetupStep.ACCESS, true, 0, false))
        assertFalse(SetupSteps.canStart(SetupStep.RULE, true, 1, false))
        assertTrue(SetupSteps.canStart(SetupStep.RULE, false, 0, false))
    }

    @Test fun `older installs with rules skip the checklist`() {
        assertTrue(SetupSteps.finished(null, 3))
        assertFalse(SetupSteps.finished(null, 0))
        assertFalse(SetupSteps.finished(false, 3))
        assertTrue(SetupSteps.finished(true, 0))
    }
}
