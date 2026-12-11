package com.wareply.app.web

import com.wareply.app.rules.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetReplyTest {
    @Test fun `google sheet links are accepted`() {
        assertTrue(SheetReply.validUrl("https://docs.google.com/spreadsheets/d/e/abc/pub?output=csv"))
        assertTrue(SheetReply.validUrl("https://DOCS.google.com/spreadsheets/d/abc/export?format=csv"))
    }

    @Test fun `other links are refused`() {
        assertFalse(SheetReply.validUrl("http://docs.google.com/spreadsheets/d/abc"))
        assertFalse(SheetReply.validUrl("https://example.com/spreadsheets/d/abc"))
        assertFalse(SheetReply.validUrl("https://docs.google.com/document/d/abc"))
        assertFalse(SheetReply.validUrl("https://docs.google.com.evil.com/spreadsheets/d/abc"))
        assertFalse(SheetReply.validUrl("https://user@docs.google.com/spreadsheets/d/abc"))
        assertFalse(SheetReply.validUrl(""))
    }

    @Test fun `redirects stay on google hosts`() {
        assertTrue(SheetReply.allowedRedirect("docs.google.com"))
        assertTrue(SheetReply.allowedRedirect("doc-0s-1k-sheets.googleusercontent.com"))
        assertFalse(SheetReply.allowedRedirect("googleusercontent.com.evil.com"))
        assertFalse(SheetReply.allowedRedirect("evil.com"))
        assertFalse(SheetReply.allowedRedirect(null))
    }

    @Test fun `csv handles quotes commas and line breaks`() {
        val rows = SheetReply.parseCsv("a,\"b, c\"\r\n\"say \"\"hi\"\"\",\"two\nlines\"\n")
        assertEquals(listOf(listOf("a", "b, c"), listOf("say \"hi\"", "two\nlines")), rows)
    }

    @Test fun `csv skips blank lines and a byte order mark`() {
        assertEquals(listOf(listOf("a", "b")), SheetReply.parseCsv("\uFEFFa,b\n\n,\n"))
    }

    @Test fun `csv without a final newline keeps the last row`() {
        assertEquals(2, SheetReply.parseCsv("a,b\nc,d").size)
    }

    @Test fun `csv drops an unfinished quoted row`() {
        assertEquals(listOf(listOf("hours", "Nine")), SheetReply.parseCsv("hours,Nine\na,\"never closed\nstill"))
    }

    @Test fun `header row is skipped only when it looks like a header`() {
        assertEquals(listOf(SheetReply.Row("price", "10")), SheetReply.rows("keyword,reply\nprice,10"))
        assertEquals(2, SheetReply.rows("keyword,reply\nprice,10\nhours,9 to 5").size)
        assertEquals(listOf(SheetReply.Row("keyword", "is a word")), SheetReply.rows("keyword,is a word"))
    }

    @Test fun `rows missing a keyword or reply are dropped`() {
        val rows = SheetReply.rows("price,\n,10\nhours,9 to 5\nonly")
        assertEquals(listOf(SheetReply.Row("hours", "9 to 5")), rows)
    }

    @Test fun `long replies are cut`() {
        val row = SheetReply.rows("a," + "x".repeat(Rule.MAX_REPLY + 20)).single()
        assertEquals(Rule.MAX_REPLY, row.reply.length)
    }

    @Test fun `huge sheets are capped`() {
        val text = (1..SheetReply.MAX_ROWS + 100).joinToString("\n") { "k$it,r$it" }
        assertTrue(SheetReply.rows(text).size <= SheetReply.MAX_ROWS)
    }

    @Test fun `find returns the first matching row ignoring case`() {
        val rows = SheetReply.rows("price,Ten\nPRICE list,Never reached\nhours,Nine")
        assertEquals("Ten", SheetReply.find(rows, "What is the Price?"))
        assertEquals("Nine", SheetReply.find(rows, "your HOURS please"))
        assertNull(SheetReply.find(rows, "hello"))
        assertNull(SheetReply.find(emptyList(), "price"))
    }

    @Test fun `diagnose counts the rows of a good sheet`() {
        val (check, rows) = SheetReply.diagnose(200, "price,Ten\nhours,Nine")
        assertEquals(SheetReply.SheetCheck.OK, check)
        assertEquals(2, rows)
    }

    @Test fun `diagnose reads a failed answer as unreachable`() {
        assertEquals(SheetReply.SheetCheck.UNREACHABLE, SheetReply.diagnose(null, null).first)
        assertEquals(SheetReply.SheetCheck.UNREACHABLE, SheetReply.diagnose(404, "not found").first)
        assertEquals(SheetReply.SheetCheck.UNREACHABLE, SheetReply.diagnose(200, null).first)
    }

    @Test fun `diagnose reads an answer without rows as a wrong structure`() {
        assertEquals(SheetReply.SheetCheck.NO_ROWS, SheetReply.diagnose(200, "").first)
        assertEquals(SheetReply.SheetCheck.NO_ROWS, SheetReply.diagnose(200, "just one column\nanother").first)
    }
}
