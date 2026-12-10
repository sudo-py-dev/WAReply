// "What's new" lines read from a GitHub release body.
package com.wareply.app.update

import com.wareply.app.update.ReleaseNote.Kind.BULLET
import com.wareply.app.update.ReleaseNote.Kind.HEADING
import com.wareply.app.update.ReleaseNote.Kind.TEXT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    private fun note(kind: ReleaseNote.Kind, text: String) = ReleaseNote(kind, text)

    @Test fun `reads a CHANGELOG section as headings and points`() {
        val body = """
            First stable release.

            ### Added
            - A **silent** status notification, see [the guide](https://example.com/guide).
            * Backups keep `opt-outs`.

            ### Fixed
            1. Home no longer flashes a warning.
        """.trimIndent()
        assertEquals(
            listOf(
                note(TEXT, "First stable release."),
                note(HEADING, "Added"),
                note(BULLET, "A silent status notification, see the guide."),
                note(BULLET, "Backups keep opt-outs."),
                note(HEADING, "Fixed"),
                note(BULLET, "Home no longer flashes a warning."),
            ),
            ReleaseNotes.parse(body),
        )
    }

    @Test fun `turns GitHub's generated notes into plain change lines`() {
        val body = "## What's Changed\r\n" +
            "* Quieter first screen on Home by @someone in https://github.com/o/r/pull/170\r\n" +
            "\r\n## New Contributors\r\n* @someone made their first contribution in https://github.com/o/r/pull/1\r\n" +
            "\r\n\r\n**Full Changelog**: https://github.com/o/r/compare/v0.1.2...v0.1.3"
        assertEquals(listOf(note(BULLET, "Quieter first screen on Home")), ReleaseNotes.parse(body))
    }

    @Test fun `nothing to show gives no notes`() {
        for (body in listOf(null, "", "  \n ", "## Changed\n", "**Full Changelog**: https://x/y")) {
            assertEquals(body.toString(), emptyList<ReleaseNote>(), ReleaseNotes.parse(body))
        }
    }

    @Test fun `drops markup and hidden direction characters`() {
        val notes = ReleaseNotes.parse("- <b>Bold</b> ‮text‬ and 👨‍👩")
        assertEquals(listOf(note(BULLET, "Bold text and 👨‍👩")), notes)
    }

    @Test fun `keeps a very long body short`() {
        val body = (1..500).joinToString("\n") { "- Change $it " + "x".repeat(1_000) }
        val notes = ReleaseNotes.parse(body)
        assertEquals(ReleaseNotes.MAX_NOTES, notes.size)
        assertTrue(notes.all { it.text.length <= ReleaseNotes.MAX_NOTE_CHARS && it.text.endsWith("…") })
    }
}
