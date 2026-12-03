package com.wareply.app.web

import com.wareply.app.rules.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebReplyTest {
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

    @Test fun `payload carries the message and sender only`() {
        val json = WebReply.payload("hi \"there\"", "Dana", null, "+972500000000", 5L)
        assertEquals(
            """{"message":"hi \"there\"","sender":"Dana","group":"","number":"+972500000000","time":5}""",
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
}
