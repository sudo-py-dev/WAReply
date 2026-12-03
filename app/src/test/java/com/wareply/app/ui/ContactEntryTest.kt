// What a picked contact adds to a rule's list.
package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactEntryTest {
    @Test
    fun prefersTheSavedName() {
        assertEquals("Dana Levi", contactEntry("  Dana Levi ", "+972 50-123-4567"))
    }

    @Test
    fun fallsBackToAnInternationalNumber() {
        assertEquals("+972501234567", contactEntry(" ", "+972 50-123-4567"))
        assertEquals("+972501234567", contactEntry(null, "+972 (50) 123 4567"))
    }

    @Test
    fun givesNothingUsable() {
        assertNull(contactEntry(null, "050-1234567"))
        assertNull(contactEntry(null, null))
        assertNull(contactEntry("x".repeat(200), null))
    }
}
