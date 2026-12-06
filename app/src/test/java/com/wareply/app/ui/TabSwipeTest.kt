package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TabSwipeTest {
    @Test fun `the tabs follow the bottom bar order`() {
        assertEquals(listOf(Page.HOME, Page.STATS, Page.SETTINGS), TabSwipe.order)
        TabSwipe.order.forEachIndexed { index, page -> assertEquals(index, TabSwipe.indexOf(page)) }
    }

    @Test fun `only the three tabs are tabs`() {
        assertTrue(TabSwipe.order.all(TabSwipe::isTab))
        listOf(Page.EDITOR, Page.AI, Page.AUTOMATION, Page.LOG, Page.WIZARD).forEach { assertFalse(it.name, TabSwipe.isTab(it)) }
        assertEquals(0, TabSwipe.indexOf(Page.EDITOR))
    }

    // Compose is not available to unit tests, so the wiring is pinned in the source.
    private val main = File("src/main/java/com/wareply/app/MainActivity.kt").readText()

    @Test fun `the tabs share one content key so the pager does the moving`() {
        assertTrue(main.contains("TabSwipe.isTab(it.page)"))
        assertTrue(main.contains("TabPager(pager, page, vm::openTab)"))
    }

    @Test fun `the bottom bar follows the pager`() {
        assertTrue(main.contains("MainTabs(pager.shownTab(), vm::openTab)"))
    }

    @Test fun `the pager does not wrap around and adds no custom gesture`() {
        val pager = File("src/main/java/com/wareply/app/ui/TabSwipe.kt").readText()
        assertTrue(pager.contains("HorizontalPager("))
        assertFalse(pager.contains("detectHorizontalDragGestures"))
        assertFalse(pager.contains("% "))
    }
}
