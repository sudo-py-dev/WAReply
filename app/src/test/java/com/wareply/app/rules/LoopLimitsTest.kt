// Exercises the reply limit ranges and defaults.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class LoopLimitsTest {
    @Test fun defaultsKeepTodaysBehavior() {
        assertEquals(5_000L, LoopLimits.DEFAULT.cooldownMs)
        assertEquals(20, LoopLimits.DEFAULT.perMinute)
    }

    @Test fun valuesAreKeptInRange() {
        assertEquals(LoopLimits(1, 1), LoopLimits.of(-5, 0))
        assertEquals(LoopLimits(60, 60), LoopLimits.of(10_000, 10_000))
        assertEquals(LoopLimits(12, 30), LoopLimits.of(12, 30))
    }

    @Test fun cooldownIsInMilliseconds() {
        assertEquals(12_000L, LoopLimits.of(12, 30).cooldownMs)
    }
}
