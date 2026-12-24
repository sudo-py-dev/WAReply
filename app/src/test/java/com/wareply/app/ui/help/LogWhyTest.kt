package com.wareply.app.ui.help

import com.wareply.app.rules.Outcome
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogWhyTest {
    @Test fun `a reply has no why button`() {
        assertFalse(hasWhy(Outcome.REPLIED))
    }

    @Test fun `every other outcome offers one`() {
        Outcome.entries.filter { it != Outcome.REPLIED }.forEach { assertTrue(it.name, hasWhy(it)) }
    }
}
