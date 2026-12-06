// Swiping sideways on a main screen moves to the next or previous bottom tab. The decision is plain
// logic so it can be tested; the gesture only measures how far the finger went.
package com.wareply.app.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal object TabSwipe {
    /** The tabs in the order of the bottom bar. */
    val order = listOf(Page.HOME, Page.STATS, Page.SETTINGS)

    /** True when a finger that moved [dx] pixels asks for the next tab. Right to left layouts mirror it. */
    fun forward(dx: Float, rtl: Boolean): Boolean = if (rtl) dx > 0f else dx < 0f

    /** The tab next to [current] in that direction, or null at either end or when [current] is not a tab. */
    fun neighbour(current: Page, forward: Boolean): Page? {
        val index = order.indexOf(current)
        if (index < 0) return null
        return order.getOrNull(if (forward) index + 1 else index - 1)
    }

    /** The tab a swipe of [totalDx] pixels leads to, or null when it was too short or there is no such tab. */
    fun target(current: Page, totalDx: Float, thresholdPx: Float, rtl: Boolean): Page? {
        if (abs(totalDx) < thresholdPx) return null
        return neighbour(current, forward(totalDx, rtl))
    }

    /** Which way a page slides in: 1 from the right edge, -1 from the left, 0 when either page is not a tab. */
    fun slideSign(from: Page, to: Page, rtl: Boolean): Int {
        val a = order.indexOf(from)
        val b = order.indexOf(to)
        if (a < 0 || b < 0 || a == b) return 0
        val forward = b > a
        return if (forward != rtl) 1 else -1
    }
}

/**
 * Lets a long sideways drag change tab. Anything inside that handles a sideways drag itself, such as a
 * text field selection or a scrolling strip, takes the drag first and no tab change happens.
 */
@Composable
internal fun Modifier.tabSwipe(current: Page, onSelect: (Page) -> Unit): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    val latest by rememberUpdatedState(onSelect)
    return pointerInput(current, rtl, threshold) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { TabSwipe.target(current, total, threshold, rtl)?.let(latest) },
            onDragCancel = { total = 0f },
            onHorizontalDrag = { _, amount -> total += amount },
        )
    }
}
