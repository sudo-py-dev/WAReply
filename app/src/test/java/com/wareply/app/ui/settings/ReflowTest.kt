// License text reflow for the licenses sheet.
package com.wareply.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ReflowTest {
    @Test
    fun joinsWrappedLinesAndKeepsParagraphs() {
        val text = "   Apache License\n   Version 2.0\r\n\r\n  1. Definitions.\n\n\n  \"License\" shall\n      mean the terms.\n"
        assertEquals("Apache License Version 2.0\n\n1. Definitions.\n\n\"License\" shall mean the terms.", reflow(text))
    }

    @Test
    fun handlesEmptyText() {
        assertEquals("", reflow(""))
        assertEquals("", reflow("\n \n"))
    }
}
