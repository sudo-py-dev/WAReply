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

    @Test fun `the pager follows the selected tab only when it is at rest on another tab`() {
        assertTrue(TabSwipe.shouldFollow(Page.HOME, settled = 2, moving = false))
        assertTrue(TabSwipe.shouldFollow(Page.SETTINGS, settled = 0, moving = false))
    }

    @Test fun `a stale selected tab never pulls a moving pager back`() {
        // The fast swipe 1 then 2 then 3: the app still says the second tab while the pager heads to the third.
        assertFalse(TabSwipe.shouldFollow(Page.STATS, settled = 2, moving = true))
        assertFalse(TabSwipe.shouldFollow(Page.STATS, settled = 1, moving = true))
    }

    @Test fun `nothing moves when both already agree or the page is not a tab`() {
        assertFalse(TabSwipe.shouldFollow(Page.STATS, settled = 1, moving = false))
        assertFalse(TabSwipe.shouldFollow(Page.EDITOR, settled = 1, moving = false))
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

    @Test fun `statistics show the cached numbers at once and neighbours stay composed`() {
        val dir = "src/main/java/com/wareply/app/ui/"
        val model = File(dir + "AppViewModel.kt").readText()
        assertTrue(model.contains("stats = it.stats ?: it.statsCache ?: Stats()"))
        assertTrue(model.contains("        refreshStats()\n    }"))
        assertTrue(File(dir + "StatsScreen.kt").readText().contains("state.stats ?: state.statsCache ?: Stats()"))
        assertTrue(File(dir + "TabSwipe.kt").readText().contains("beyondViewportPageCount = 1"))
    }
}
