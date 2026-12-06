// The three main tabs as a pager: the next tab follows the finger, then settles on the nearest tab.
// The bottom bar and the pager stay in step in both directions. Only the tab to be shown next to the
// current one is composed while dragging, and the pager reads the layout direction, so Hebrew and
// Arabic swipe the other way.
package com.wareply.app.ui

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first

internal object TabSwipe {
    /** The tabs in the order of the bottom bar. */
    val order = listOf(Page.HOME, Page.STATS, Page.SETTINGS)

    /** The pager index of [page], or 0 when it is not a tab. */
    fun indexOf(page: Page): Int = order.indexOf(page).coerceAtLeast(0)

    fun isTab(page: Page): Boolean = page in order

    /**
     * Whether the pager must be moved to follow the app's selected tab. Only when the pager is at rest on a
     * different tab: while a finger or a settle is moving it, the pager decides and the state catches up.
     */
    fun shouldFollow(selected: Page, settled: Int, moving: Boolean): Boolean =
        isTab(selected) && !moving && indexOf(selected) != settled
}

/** The pager's state, starting on [current]. Create it where the bottom bar is, so the bar can follow the drag. */
@Composable
internal fun rememberTabPager(current: Page): PagerState =
    rememberPagerState(initialPage = TabSwipe.indexOf(current)) { TabSwipe.order.size }

/** The tab the pager is heading to, for the bottom bar to mark while the finger is still moving. */
internal fun PagerState.shownTab(): Page = TabSwipe.order[targetPage.coerceIn(0, TabSwipe.order.lastIndex)]

/**
 * Shows [content] for each tab in a pager. A bar tap or any other change of [current] animates to that
 * tab, and a finished swipe reports the new tab through [onSelect]. A child that handles its own
 * sideways drag keeps it, and there is no wrap-around.
 */
@Composable
internal fun TabPager(pager: PagerState, current: Page, onSelect: (Page) -> Unit, content: @Composable (Page) -> Unit) {
    val latestCurrent by rememberUpdatedState(current)
    val latestSelect by rememberUpdatedState(onSelect)
    var placed by remember { mutableStateOf(false) }
    // The pager leads. Its settled tab is reported to the app; the app's tab only moves the pager when
    // the change came from elsewhere (back button) and the pager is at rest, so a stale update can never
    // pull a fast swipe back a page.
    LaunchedEffect(current) {
        if (!placed) {
            // Coming back from another page: jump to the tab, do not slide across the others.
            placed = true
            pager.scrollToPage(TabSwipe.indexOf(current))
            return@LaunchedEffect
        }
        // A new bar tap or change cancels the running animation here, then waits for the pager to rest.
        snapshotFlow { pager.isScrollInProgress }.first { !it }
        // Two frames let the pager's own report reach the app before the two are compared.
        withFrameNanos { }
        withFrameNanos { }
        if (TabSwipe.shouldFollow(latestCurrent, pager.settledPage, pager.isScrollInProgress)) {
            pager.animateScrollToPage(TabSwipe.indexOf(latestCurrent))
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { index ->
            val tab = TabSwipe.order[index.coerceIn(0, TabSwipe.order.lastIndex)]
            if (tab != latestCurrent) latestSelect(tab)
        }
    }
    HorizontalPager(state = pager, beyondViewportPageCount = 1, key = { TabSwipe.order[it] }) { index -> content(TabSwipe.order[index]) }
}
