package com.wareply.app.ui.draft

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingDotsTest {
    @Test fun aDotIsAtRestAtTheStartAndTopHalfwayThroughItsRise() {
        assertEquals(0f, typingBounce(0f, 0), 0.001f)
        assertEquals(1f, typingBounce(0.25f, 0), 0.001f)
        assertEquals(0f, typingBounce(0.75f, 0), 0.001f)
    }

    @Test fun eachDotRepeatsTheOneBeforeItALittleLater() {
        for (time in listOf(0.05f, 0.2f, 0.4f, 0.9f)) {
            assertEquals(typingBounce(time, 0), typingBounce(time + 0.15f, 1), 0.001f)
            assertEquals(typingBounce(time, 1), typingBounce(time + 0.15f, 2), 0.001f)
        }
        assertTrue(typingBounce(0.1f, 0) > typingBounce(0.1f, 1))
    }

    @Test fun staysBetweenRestAndTopThroughTheWholeCycle() {
        for (step in 0..100) {
            for (dot in 0..2) {
                val bounce = typingBounce(step / 100f, dot)
                assertTrue(bounce in 0f..1f)
            }
        }
    }
}
