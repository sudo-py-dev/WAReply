// The insert sheet offers every reply placeholder, and inserting respects spacing and the reply limit.
package com.wareply.app.ui

import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsertSheetTest {
    @Test
    fun offersExactlyTheEnginePlaceholders() {
        assertEquals(RuleEngine.PLACEHOLDERS, insertSheetTokens)
    }

    @Test
    fun addsASpaceOnlyWhenNeeded() {
        assertEquals("{name}", insertToken("", "{name}"))
        assertEquals("Hi {name}", insertToken("Hi", "{name}"))
        assertEquals("Hi {name}", insertToken("Hi ", "{name}"))
        assertEquals("Hi\n{name}", insertToken("Hi\n", "{name}"))
    }

    @Test
    fun refusesToGrowPastTheReplyLimit() {
        val almostFull = "x".repeat(Rule.MAX_REPLY - "{name}".length)
        val endsInSpace = almostFull.dropLast(1) + " "
        assertEquals("exactly at the limit is fine", Rule.MAX_REPLY, insertToken(endsInSpace, "{name}")?.length)
        assertNull(insertToken(almostFull, "{name}"))
    }
}
