// Exercises the reply log: capping, ordering, cleaning and reading untrusted stored data.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyLogTest {
    private fun entry(at: Long, chat: String = "Dana", outcome: Outcome = Outcome.REPLIED) =
        LogEntry(at = at, chat = chat, outcome = outcome)

    @Test fun newestEntryComesFirst() {
        val entries = ReplyLog.add(listOf(entry(1)), entry(2))
        assertEquals(listOf(2L, 1L), entries.map { it.at })
    }

    @Test fun theLogIsCappedAndKeepsTheNewest() {
        var entries = emptyList<LogEntry>()
        for (i in 1..ReplyLog.MAX_ENTRIES + 25) entries = ReplyLog.add(entries, entry(i.toLong()))
        assertEquals(ReplyLog.MAX_ENTRIES, entries.size)
        assertEquals((ReplyLog.MAX_ENTRIES + 25).toLong(), entries.first().at)
        assertEquals(26L, entries.last().at)
    }

    @Test fun aFallbackReplyIsKeptAndOlderEntriesReadAsNormalReplies() {
        val fallback = LogEntry(5, "Dana", outcome = Outcome.REPLIED, ruleName = "AI", fallback = true)
        assertTrue(ReplyLog.decode(ReplyLog.encode(listOf(fallback))).single().fallback)
        // Entries written before the flag existed have no such field.
        assertFalse(ReplyLog.decode("""[{"at":4,"chat":"Dana","outcome":"REPLIED"}]""").single().fallback)
    }

    @Test fun encodingRoundTrips() {
        val original = listOf(
            LogEntry(3, "Team", group = true, outcome = Outcome.NO_RULE, verdict = Verdict.NO_TEXT_MATCH),
            LogEntry(2, "Dana", outcome = Outcome.REPLIED, ruleName = "Hours"),
            entry(1, outcome = Outcome.NO_REPLY_BUTTON),
        )
        assertEquals(original, ReplyLog.decode(ReplyLog.encode(original)))
    }

    @Test fun garbageDecodesToAnEmptyLog() {
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode(null))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode(""))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode("   "))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode("not json"))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode("{\"a\":1}"))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode("[{\"at\":\"x\"}]"))
    }

    @Test fun storedLabelsAreCleanedAndShortened() {
        val dirty = "[{\"at\":5,\"chat\":\"Dana\\nLevi\\u0007${"x".repeat(200)}\",\"outcome\":\"REPLIED\",\"ruleName\":\"A\\nB\"}]"
        val entry = ReplyLog.decode(dirty).single()
        assertTrue(entry.chat.length <= ReplyLog.MAX_LABEL)
        assertFalse(entry.chat.any { it.isISOControl() })
        assertEquals("AB", entry.ruleName)
    }

    @Test fun storedEntriesAreSortedAndCapped() {
        val many = (1..ReplyLog.MAX_ENTRIES + 10).map { entry(it.toLong()) }.shuffled()
        val raw = "[" + many.joinToString(",") { "{\"at\":${it.at},\"chat\":\"c\",\"outcome\":\"REPLIED\"}" } + "]"
        val decoded = ReplyLog.decode(raw)
        assertEquals(ReplyLog.MAX_ENTRIES, decoded.size)
        assertEquals(decoded.map { it.at }.sortedDescending(), decoded.map { it.at })
    }

    @Test fun unknownFieldsAreIgnored() {
        val entry = ReplyLog.decode("[{\"at\":1,\"chat\":\"c\",\"outcome\":\"REPLIED\",\"future\":true}]").single()
        assertEquals(Outcome.REPLIED, entry.outcome)
    }

    @Test fun labelHandlesNullAndBlank() {
        assertEquals("", ReplyLog.label(null))
        assertEquals("", ReplyLog.label("  \n "))
        assertEquals("a b", ReplyLog.label("  a b  "))
    }

    @Test fun theLogNeverCarriesMessageText() {
        // The model has no field for message text, so none can be stored by mistake.
        val fields = LogEntry::class.java.declaredFields.map { it.name }.toSet()
        assertFalse("body" in fields || "text" in fields || "message" in fields)
    }

    @Test fun onlySentRepliesStayInTheLog() {
        val mixed = Outcome.entries.mapIndexed { i, o -> entry(i.toLong(), outcome = o) }
        val kept = ReplyLog.onlySent(mixed).map { it.outcome }
        assertEquals(setOf(Outcome.REPLIED, Outcome.PARTIAL_REPLY), kept.toSet())
        assertEquals(2, kept.size)
    }

    @Test fun theCheckupSeesAMissingReplyButtonWithoutAnyChatDetail() {
        val sent = listOf(entry(5), entry(1))
        assertEquals(sent, ReplyLog.forCheckup(sent, 0L))
        val withNote = ReplyLog.forCheckup(sent, 3L)
        assertEquals(listOf(5L, 3L, 1L), withNote.map { it.at })
        val note = withNote[1]
        assertEquals(Outcome.NO_REPLY_BUTTON, note.outcome)
        assertEquals("", note.chat)
    }
}
