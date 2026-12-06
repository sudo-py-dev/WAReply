// Drag to reorder: how far a finger has moved a rule row, as whole rows. Pure logic, so it can be tested.
package com.wareply.app.ui

import kotlin.math.abs

/** Whole rows the drag has crossed, signed: negative is up. Under half a row it is not a move yet. */
internal fun rowsDragged(offset: Float, rowHeight: Float): Int {
    if (rowHeight <= 0f) return 0
    val rows = (abs(offset) / rowHeight + 0.5f).toInt()
    return if (offset < 0f) -rows else rows
}

/** What the next drag step starts from once [rows] were applied, so a long drag keeps moving the rule. */
internal fun dragRemainder(offset: Float, rowHeight: Float, rows: Int): Float = offset - rows * rowHeight
