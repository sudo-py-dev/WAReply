// Turns a GitHub release body (Markdown) into short plain lines for the update dialog. Pure logic.
package com.wareply.app.update

/** One line of "What's new": a section title such as "Fixed", a bullet point, or plain text. */
data class ReleaseNote(val kind: Kind, val text: String) {
    enum class Kind { HEADING, BULLET, TEXT }
}

object ReleaseNotes {
    internal const val MAX_NOTES = 40
    internal const val MAX_NOTE_CHARS = 400

    private val heading = Regex("^#{1,6}\\s+(.*)$")
    private val bullet = Regex("^(?:[-*+]|[0-9]{1,3}[.)])\\s+(.*)$")
    private val link = Regex("\\[([^\\]]*)]\\([^)]*\\)")
    private val tag = Regex("<[^>]{0,200}>")

    // GitHub's generated notes end every line with " by @someone in https://github.com/.../pull/1".
    private val generatedCredit = Regex("\\s+by\\s+@\\S+\\s+in\\s+https?://\\S+$")
    private val bareUrl = Regex("https?://\\S+")

    // Text direction and invisible format characters could make a line read differently than it is.
    private val hidden = Regex("[\\p{Cc}\\p{Cf}&&[^\\u200D]]")

    private val dropped = setOf("what's changed", "what’s changed", "new contributors")

    /** The notes a person can read, or an empty list when there is nothing worth showing. */
    fun parse(body: String?): List<ReleaseNote> {
        if (body.isNullOrBlank()) return emptyList()
        val notes = mutableListOf<ReleaseNote>()
        var skipSection = false
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("**Full Changelog**")) continue
            val title = heading.matchEntire(line)
            if (title != null) {
                val text = clean(title.groupValues[1])
                val lower = text.lowercase()
                // "New Contributors" lists GitHub accounts, not changes; skip its lines too.
                skipSection = lower == "new contributors"
                if (text.isNotEmpty() && lower !in dropped) notes += ReleaseNote(ReleaseNote.Kind.HEADING, text)
                continue
            }
            if (skipSection) continue
            val item = bullet.matchEntire(line)
            val kind = if (item != null) ReleaseNote.Kind.BULLET else ReleaseNote.Kind.TEXT
            val text = clean((item?.groupValues?.get(1) ?: line).replace(generatedCredit, ""))
            if (text.isNotEmpty()) notes += ReleaseNote(kind, text)
            if (notes.size > MAX_NOTES * 2) break
        }
        return notes.withoutEmptyHeadings().take(MAX_NOTES)
    }

    private fun clean(text: String): String {
        val plain = text
            .replace(link, "$1")
            .replace(tag, "")
            .replace(generatedCredit, "")
            .replace(bareUrl, "")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(hidden, "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (plain.length <= MAX_NOTE_CHARS) plain else plain.take(MAX_NOTE_CHARS - 1).trimEnd() + "…"
    }

    /** A heading is kept only when at least one line follows it before the next heading. */
    private fun List<ReleaseNote>.withoutEmptyHeadings(): List<ReleaseNote> = filterIndexed { index, note ->
        note.kind != ReleaseNote.Kind.HEADING || getOrNull(index + 1)?.let { it.kind != ReleaseNote.Kind.HEADING } == true
    }
}
