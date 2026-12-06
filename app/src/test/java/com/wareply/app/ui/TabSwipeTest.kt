package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabSwipeTest {
    private val far = 200f
    private val limit = 96f

    @Test fun `the tabs follow the bottom bar order`() {
        assertEquals(listOf(Page.HOME, Page.STATS, Page.SETTINGS), TabSwipe.order)
    }

    @Test fun `a swipe left goes forward and right goes back in a left to right layout`() {
        assertEquals(Page.STATS, TabSwipe.target(Page.HOME, -far, limit, rtl = false))
        assertEquals(Page.SETTINGS, TabSwipe.target(Page.STATS, -far, limit, rtl = false))
        assertEquals(Page.HOME, TabSwipe.target(Page.STATS, far, limit, rtl = false))
    }

    @Test fun `right to left layouts mirror the direction`() {
        assertEquals(Page.STATS, TabSwipe.target(Page.HOME, far, limit, rtl = true))
        assertEquals(Page.HOME, TabSwipe.target(Page.STATS, -far, limit, rtl = true))
    }

    @Test fun `there is no tab past either end`() {
        assertNull(TabSwipe.target(Page.HOME, far, limit, rtl = false))
        assertNull(TabSwipe.target(Page.SETTINGS, -far, limit, rtl = false))
    }

    @Test fun `a short drag does nothing`() {
        assertNull(TabSwipe.target(Page.STATS, -(limit - 1), limit, rtl = false))
        assertNull(TabSwipe.target(Page.STATS, 0f, limit, rtl = false))
    }

    @Test fun `only the three tabs swipe`() {
        listOf(Page.EDITOR, Page.AI, Page.AUTOMATION, Page.LOG).forEach {
            assertNull(it.name, TabSwipe.target(it, -far, limit, rtl = false))
            assertNull(it.name, TabSwipe.target(it, far, limit, rtl = true))
        }
    }

    @Test fun `a page slides in from the side it sits on`() {
        assertEquals(1, TabSwipe.slideSign(Page.HOME, Page.STATS, rtl = false))
        assertEquals(-1, TabSwipe.slideSign(Page.SETTINGS, Page.HOME, rtl = false))
        assertEquals(-1, TabSwipe.slideSign(Page.HOME, Page.STATS, rtl = true))
        assertEquals(1, TabSwipe.slideSign(Page.STATS, Page.HOME, rtl = true))
        assertEquals(0, TabSwipe.slideSign(Page.HOME, Page.AI, rtl = false))
        assertEquals(0, TabSwipe.slideSign(Page.HOME, Page.HOME, rtl = false))
    }
}
