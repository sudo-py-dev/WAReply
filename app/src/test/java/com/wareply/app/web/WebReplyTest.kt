package com.wareply.app.web

import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebReplyTest {
    @Test fun `removing an online source preserves the other sources and written replies`() {
        val rule = Rule(
            id = "online",
            trigger = "hours",
            replies = listOf("Open at nine", "Closed on Sundays"),
            replyMode = ReplyMode.RANDOM,
            webUrl = "https://example.com/reply",
            webHeaders = "X-Demo: test",
            aiPrompt = "Answer opening-hours questions",
            sheetUrl = "https://docs.google.com/spreadsheets/d/example/export?format=csv",
        )
        assertEquals(rule.copy(webUrl = "", webHeaders = ""), WebReply.Source.WEB.removeFrom(rule))
        assertEquals(rule.copy(aiPrompt = ""), WebReply.Source.AI.removeFrom(rule))
        assertEquals(rule.copy(sheetUrl = ""), WebReply.Source.SHEET.removeFrom(rule))
        assertTrue(WebReply.Source.WEB.hasSettings(rule.copy(webUrl = "")))
    }

    @Test fun `written-only mode removes every online setting and keeps the written rule`() {
        val written = Rule(id = "written", trigger = "hello", replies = listOf("Hi", "Good to hear from you"), replyMode = ReplyMode.RANDOM)
        val online = written.copy(webUrl = "https://example.com", webHeaders = "X-Demo: test", aiPrompt = "Greet", sheetUrl = "https://example.com/sheet")
        val restored = WebReply.writtenOnly(online)
        assertEquals(written, restored)
        assertTrue(WebReply.Source.entries.none { it.hasSettings(restored) })
        assertEquals(written.replies, WebReply.choose(emptyList(), restored.replies))
    }

    @Test fun `online parsers reject overdeep response metadata`() {
        val nested = "[".repeat(32) + "0" + "]".repeat(32)
        val web = """{"reply":"hello","metadata":$nested}"""
        val ai = """{"choices":[{"message":{"content":"hello"}}],"metadata":$nested}"""
        assertEquals(emptyList<String>(), WebReply.parse(web))
        assertNull(AiReply.parse(ai))
    }

    @Test fun `online reply text preserves line breaks and rejects control data`() {
        assertEquals("שלום\nمرحبا", WebReply.cleanReply(" שלום\nمرحبا "))
        assertNull(WebReply.cleanReply("hello\u0000"))
    }

    @Test fun `https addresses are accepted`() {
        assertTrue(WebReply.validUrl("https://example.com/hook"))
        assertTrue(WebReply.validUrl("  https://example.com:8443/a?b=1  "))
        assertTrue(WebReply.validUrl("HTTPS://example.com"))
    }

    @Test fun `unsafe or broken addresses are refused`() {
        assertFalse(WebReply.validUrl(""))
        assertFalse(WebReply.validUrl("   "))
        assertFalse(WebReply.validUrl("http://example.com"))
        assertFalse(WebReply.validUrl("ftp://example.com"))
        assertFalse(WebReply.validUrl("https://"))
        assertFalse(WebReply.validUrl("https://user:pw@example.com"))
        assertFalse(WebReply.validUrl("https://exa mple.com"))
        assertFalse(WebReply.validUrl("example.com"))
        assertFalse(WebReply.validUrl("https://example.com/\u0000"))
        assertFalse(WebReply.validUrl("https://example.com/" + "a".repeat(WebReply.MAX_URL)))
    }

    @Test fun `answers in the message-object form are read too`() {
        assertEquals(listOf("a", "b"), WebReply.parse("""{"replies":[{"message":"a","delay":3},{"message":"b"},{"x":1},7]}"""))
        assertEquals(listOf("c"), WebReply.parse("""{"reply":{"message":"c"}}"""))
    }

    @Test fun `headers need one name and value per line`() {
        assertEquals(emptyList<Pair<String, String>>(), WebReply.headers(" \n "))
        assertEquals(listOf("Authorization" to "Bearer abc", "X-Shop" to "7"), WebReply.headers("Authorization: Bearer abc\n\nX-Shop:7"))
        assertEquals(null, WebReply.headers("no colon"))
        assertEquals(null, WebReply.headers("Host: evil.example"))
        assertEquals(null, WebReply.headers("Content-Type: text/plain"))
        assertEquals(null, WebReply.headers("Bad Name: x"))
        assertEquals(null, WebReply.headers("X-Empty:"))
        assertEquals(null, WebReply.headers("X-Tab: a\u0007b"))
        assertEquals(null, WebReply.headers((1..11).joinToString("\n") { "X-$it: v" }))
    }

    @Test fun `log payload carries the reply`() {
        val json = WebReply.logPayload("hi", "hello", "Dana", null, "+972500000000", "Greeting", 9L)
        assertTrue(json.contains("\"reply\":\"hello\""))
        assertTrue(json.contains("\"rule\":\"Greeting\""))
        assertTrue(json.contains("\"isGroup\":false"))
    }

    @Test fun `payload carries the message and sender only`() {
        val json = WebReply.payload("hi \"there\"", "Dana", null, "+972500000000", 5L, "Prices")
        assertEquals(
            """{"message":"hi \"there\"","sender":"Dana","group":"","isGroup":false,"number":"+972500000000","rule":"Prices","time":5}""",
            json,
        )
    }

    @Test fun `payload cuts a very long message`() {
        val json = WebReply.payload("x".repeat(Rule.MAX_MESSAGE + 50), null, null, null, 0L)
        assertTrue(json.contains("x".repeat(Rule.MAX_MESSAGE) + "\""))
    }

    @Test fun `single reply is read`() {
        assertEquals(listOf("hello"), WebReply.parse("""{"reply":" hello "}"""))
    }

    @Test fun `several replies are read and capped`() {
        assertEquals(listOf("a", "b"), WebReply.parse("""{"replies":["a","","  ","b"]}"""))
        val many = (1..9).joinToString(",") { "\"r$it\"" }
        assertEquals(Rule.MAX_REPLIES, WebReply.parse("""{"replies":[$many]}""").size)
    }

    @Test fun `long reply is cut`() {
        val out = WebReply.parse("""{"reply":"${"y".repeat(Rule.MAX_REPLY + 10)}"}""")
        assertEquals(Rule.MAX_REPLY, out.single().length)
    }

    @Test fun `odd answers give nothing`() {
        assertTrue(WebReply.parse("").isEmpty())
        assertTrue(WebReply.parse("plain text").isEmpty())
        assertTrue(WebReply.parse("[\"a\"]").isEmpty())
        assertTrue(WebReply.parse("{}").isEmpty())
        assertTrue(WebReply.parse("""{"reply":5}""").isEmpty())
        assertTrue(WebReply.parse("""{"reply":null}""").isEmpty())
        assertTrue(WebReply.parse("""{"reply":"   "}""").isEmpty())
        assertTrue(WebReply.parse("""{"replies":[1,null,{"a":1}]}""").isEmpty())
        assertTrue(WebReply.parse("{\"reply\":\"" + "z".repeat(WebReply.MAX_RESPONSE_BYTES) + "\"}").isEmpty())
    }

    @Test fun `fallback is used when the web gives nothing`() {
        assertEquals(listOf("static"), WebReply.choose(emptyList(), listOf("static")))
        assertEquals(listOf("web"), WebReply.choose(listOf("web"), listOf("static")))
    }

    @Test fun `the first used source is shown first`() {
        assertEquals(WebReply.Source.WEB, WebReply.firstSource(Rule(id = "r")))
        assertEquals(WebReply.Source.AI, WebReply.firstSource(Rule(id = "r", aiPrompt = "Be brief")))
        assertEquals(WebReply.Source.SHEET, WebReply.firstSource(Rule(id = "r", sheetUrl = "https://docs.google.com/spreadsheets/d/x")))
        assertEquals(WebReply.Source.WEB, WebReply.firstSource(Rule(id = "r", webUrl = "https://a.example", aiPrompt = "x")))
    }

    @Test fun `a test finds bad settings before sending anything`() {
        assertEquals(WebReply.Check.BAD_ADDRESS, WebReply.precheck("http://a.example", ""))
        assertEquals(WebReply.Check.BAD_ADDRESS, WebReply.precheck("", ""))
        assertEquals(WebReply.Check.BAD_HEADERS, WebReply.precheck("https://a.example", "no colon here"))
        assertEquals(null, WebReply.precheck("https://a.example", "X-Token: abc"))
    }

    @Test fun `a test passes only with a usable answer`() {
        assertEquals(WebReply.Check.NO_ANSWER, WebReply.verdict(emptyList()))
        assertEquals(WebReply.Check.OK, WebReply.verdict(listOf("Hi")))
    }
}
