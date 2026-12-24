// The insert sheet offers every reply placeholder.
package com.wareply.app.ui.editor

import com.wareply.app.rules.RuleEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class InsertSheetTest {
    @Test
    fun offersExactlyTheEnginePlaceholders() {
        assertEquals(RuleEngine.PLACEHOLDERS, insertSheetTokens)
    }
}
