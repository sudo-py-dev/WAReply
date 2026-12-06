package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RuleReorderTest {
    @Test fun `less than half a row is not a move`() {
        assertEquals(0, rowsDragged(40f, 100f))
        assertEquals(0, rowsDragged(-49f, 100f))
    }

    @Test fun `half a row or more moves one row in the drag direction`() {
        assertEquals(1, rowsDragged(50f, 100f))
        assertEquals(-1, rowsDragged(-60f, 100f))
        assertEquals(2, rowsDragged(160f, 100f))
    }

    @Test fun `an unknown row height never moves`() {
        assertEquals(0, rowsDragged(500f, 0f))
    }

    @Test fun `the remainder carries over after a move`() {
        assertEquals(-30f, dragRemainder(70f, 100f, 1), 0.001f)
        assertEquals(30f, dragRemainder(-70f, 100f, -1), 0.001f)
    }
}
