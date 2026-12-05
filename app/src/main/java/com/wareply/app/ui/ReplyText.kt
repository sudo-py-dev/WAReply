// Text edits for the reply field at the cursor: inserting a placeholder and WhatsApp formatting marks.
package com.wareply.app.ui

import com.wareply.app.rules.Rule

/** A reply's text with its selection; [start] and [end] are equal for a plain cursor. */
data class ReplyEdit(val text: String, val start: Int, val end: Int)

/** WhatsApp's formatting marks, wrapped around the selected text. */
enum class Format(val mark: String) {
    BOLD("*"),
    ITALIC("_"),
    STRIKE("~"),
    MONO("```"),
}

object ReplyText {
    /**
     * [token] in place of the selection, with the cursor after it, or null when it would not fit.
     * A space goes in front when the token would otherwise stick to the word before it.
     */
    fun insert(edit: ReplyEdit, token: String): ReplyEdit? {
        val (from, to) = bounds(edit)
        val glued = from > 0 && !edit.text[from - 1].isWhitespace()
        val piece = if (glued) " $token" else token
        val text = edit.text.replaceRange(from, to, piece)
        if (text.length > Rule.MAX_REPLY) return null
        return ReplyEdit(text, from + piece.length, from + piece.length)
    }

    /**
     * The selection wrapped in [format]'s mark, still selected. With nothing selected the two
     * marks go in at the cursor with the cursor between them, ready to type. Null when it would not fit.
     */
    fun wrap(edit: ReplyEdit, format: Format): ReplyEdit? {
        val (from, to) = bounds(edit)
        val mark = format.mark
        val text = edit.text.substring(0, from) + mark + edit.text.substring(from, to) + mark + edit.text.substring(to)
        if (text.length > Rule.MAX_REPLY) return null
        return ReplyEdit(text, from + mark.length, to + mark.length)
    }

    /** The selection clamped to the text and put in order, since a selection can run backwards. */
    private fun bounds(edit: ReplyEdit): Pair<Int, Int> {
        val a = edit.start.coerceIn(0, edit.text.length)
        val b = edit.end.coerceIn(0, edit.text.length)
        return minOf(a, b) to maxOf(a, b)
    }
}
