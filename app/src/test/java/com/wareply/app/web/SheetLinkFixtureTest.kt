package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

// A real share link as users paste it. The normal tests are offline; the live test runs only when
// WAREPLY_LIVE_SHEET=1 is set (never in CI).
class SheetLinkFixtureTest {
    private val id = "1Qipy3yYy5fiId57HGi_TGaABYiLM4yMUrqpLdEUX0-8"
    private val share = "https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing"
    private val export = "https://docs.google.com/spreadsheets/d/$id/export?format=csv"

    @Test fun `the pasted share link is a valid sheet link`() {
        assertTrue(SheetReply.validUrl(share))
    }

    @Test fun `the share link becomes a csv export`() {
        assertEquals(export, SheetReply.csvUrl(share))
        assertTrue(SheetReply.validUrl(SheetReply.csvUrl(share)))
    }

    @Test fun `other share shapes convert too`() {
        assertEquals(export, SheetReply.csvUrl("https://docs.google.com/spreadsheets/d/$id/edit"))
        assertEquals(export, SheetReply.csvUrl("https://docs.google.com/spreadsheets/d/$id"))
        assertEquals(export, SheetReply.csvUrl("  $share  "))
        assertEquals("$export&gid=123", SheetReply.csvUrl("https://docs.google.com/spreadsheets/d/$id/edit?gid=123"))
        assertEquals("$export&gid=45", SheetReply.csvUrl("https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing#gid=45"))
    }

    @Test fun `export and publish links are left alone`() {
        assertEquals(export, SheetReply.csvUrl(export))
        val pub = "https://docs.google.com/spreadsheets/d/e/2PACX-abc/pub?output=csv"
        assertEquals(pub, SheetReply.csvUrl(pub))
    }

    @Test fun `bad links are not rewritten`() {
        val bad = "https://example.com/spreadsheets/d/$id/edit"
        assertEquals(bad, SheetReply.csvUrl(bad))
        assertFalse(SheetReply.validUrl(SheetReply.csvUrl(bad)))
        assertEquals("", SheetReply.csvUrl(""))
    }

    @Test fun `live sheet downloads and parses`() {
        assumeTrue("set WAREPLY_LIVE_SHEET=1 to run", System.getenv("WAREPLY_LIVE_SHEET") == "1")
        val text = WebClient.download(share)
        assertTrue("download failed or sheet is not shared", text.isNotEmpty())
        assertFalse("got a web page, not csv", text.trimStart().startsWith("<"))
        assertTrue(SheetReply.parseCsv(text).isNotEmpty())
        assertTrue(SheetReply.rows(text).size <= SheetReply.MAX_ROWS)
    }
}
