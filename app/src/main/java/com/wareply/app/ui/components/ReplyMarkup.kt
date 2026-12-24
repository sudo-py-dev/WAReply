// Reads the same marks the reply editor inserts (bold, italic, strike, mono) so a list row can show
// the formatting instead of raw asterisks. Pure logic: no Compose, never throws, and does one pass
// over the text, so it is cheap in a list.
package com.wareply.app.ui.components

import com.wareply.app.rules.Rule

/** [format] applies to [start] until [end] (end exclusive) of [Marked.text]. */
data class MarkSpan(val start: Int, val end: Int, val format: Format)

/** The text with its marks removed, and where each format applies. */
data class Marked(val text: String, val spans: List<MarkSpan>)

object ReplyMarkup {
    private const val MAX_DEPTH = 3
    private const val MAX_LENGTH = 4000

    fun parse(source: String): Marked {
        val text = source.take(MAX_LENGTH)
        val out = StringBuilder()
        val spans = ArrayList<MarkSpan>()
        read(text, 0, text.length, MAX_DEPTH, out, spans)
        return Marked(out.toString(), spans)
    }

    private fun word(c: Char) = c.isLetterOrDigit()

    /** The mark that opens at [i], or null when this is plain text. */
    private fun markAt(text: String, i: Int, end: Int): Format? = when {
        text.startsWith("```", i) && i + 3 <= end -> Format.MONO
        text[i] == '*' -> Format.BOLD
        text[i] == '_' -> Format.ITALIC
        text[i] == '~' -> Format.STRIKE
        else -> null
    }

    private fun read(text: String, from: Int, to: Int, depth: Int, out: StringBuilder, spans: MutableList<MarkSpan>) {
        var i = from
        while (i < to) {
            val format = if (depth > 0) markAt(text, i, to) else null
            val closing = format?.let { close(text, i, to, it) } ?: -1
            if (format == null || closing < 0) {
                out.append(text[i])
                i++
                continue
            }
            val mark = format.mark
            val start = out.length
            if (format == Format.MONO) {
                out.append(text, i + mark.length, closing)
            } else {
                read(text, i + mark.length, closing, depth - 1, out, spans)
            }
            if (out.length > start) spans.add(MarkSpan(start, out.length, format))
            i = closing + mark.length
        }
    }

    /**
     * Where the closing mark for the one at [open] starts, or -1. The mark opens at a word edge, hugs
     * non-space text, and a single-line mark does not run past the end of its line.
     */
    private fun close(text: String, open: Int, to: Int, format: Format): Int {
        val mark = format.mark
        if (open > 0 && word(text[open - 1])) return -1
        val first = open + mark.length
        if (first >= to || (text[first].isWhitespace() && format != Format.MONO)) return -1
        var j = first
        while (j < to) {
            if (format != Format.MONO && text[j] == '\n') return -1
            if (text.startsWith(mark, j) && j > first) {
                val hugs = format == Format.MONO || !text[j - 1].isWhitespace()
                val edge = j + mark.length >= to || !word(text[j + mark.length])
                if (hugs && edge) return j
            }
            j++
        }
        return -1
    }
}

/** WhatsApp's formatting marks, wrapped around the selected text. */
enum class Format(val mark: String) {
    BOLD("*"),
    ITALIC("_"),
    STRIKE("~"),
    MONO("```"),
}
