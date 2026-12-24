package com.wareply.app.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSearchTest {
    @Test fun `search shows from six rules`() {
        assertFalse(showSearch(0))
        assertFalse(showSearch(5))
        assertTrue(showSearch(6))
    }
}
