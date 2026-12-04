package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Every address WAReply calls must be https, before the first request and after every redirect.
class HttpsOnlyTest {
    @Test fun `only https addresses pass`() {
        assertTrue(WebReply.validUrl("https://example.com/hook"))
        assertTrue(WebReply.validUrl("HTTPS://example.com/hook"))
        listOf(
            "http://example.com", "HTTP://example.com", "ftp://example.com", "file:///etc/hosts", "javascript:alert(1)",
            "content://x/y", "data:text/plain,hi", "ws://example.com", "wss://example.com", "//example.com", "example.com",
            "https:///nohost", "https://user:pass@example.com", "https://exa mple.com", " http://example.com", "",
        ).forEach { assertFalse(it, WebReply.validUrl(it)) }
    }

    @Test fun `a sheet link must be https on docs dot google dot com`() {
        assertTrue(SheetReply.validUrl("https://docs.google.com/spreadsheets/d/e/abc/pub?output=csv"))
        assertFalse(SheetReply.validUrl("http://docs.google.com/spreadsheets/d/e/abc/pub?output=csv"))
        assertFalse(SheetReply.validUrl("https://docs.google.com.evil.example/spreadsheets/d/e/abc"))
        assertFalse(SheetReply.validUrl("https://evil.example/spreadsheets/d/e/abc"))
        assertFalse(SheetReply.validUrl("https://docs.google.com/other/path"))
    }

    @Test fun `a sheet redirect never downgrades or leaves Google`() {
        assertTrue(SheetReply.redirectAllowed("https://docs.google.com/spreadsheets/d/e/abc/pub?output=csv"))
        assertTrue(SheetReply.redirectAllowed("https://doc-0c-1a-sheets.googleusercontent.com/export/x"))
        assertFalse(SheetReply.redirectAllowed("http://docs.google.com/spreadsheets/d/e/abc"))
        assertFalse(SheetReply.redirectAllowed("http://doc-0c-1a-sheets.googleusercontent.com/export/x"))
        assertFalse(SheetReply.redirectAllowed("https://googleusercontent.com.evil.example/x"))
        assertFalse(SheetReply.redirectAllowed("https://evil.example/x"))
        assertFalse(SheetReply.redirectAllowed("/relative/path"))
        assertFalse(SheetReply.redirectAllowed(""))
    }

    @Test fun `every built in AI address is https`() {
        AiProvider.entries.filter { it.endpoint.isNotEmpty() }.forEach { assertTrue(it.name, WebReply.validUrl(it.endpoint)) }
        assertEquals("https", java.net.URI(AiReply.DEFAULT_ENDPOINT).scheme)
    }

    @Test fun `an http AI address is refused`() {
        assertFalse(WebReply.validUrl("http://api.openai.com/v1/chat/completions"))
    }
}
