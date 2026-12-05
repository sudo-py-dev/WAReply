// Offline coverage of the limits and text handling shared by online reply sources.
package com.wareply.app.web

import com.wareply.app.rules.Rule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineInputBoundaryTest {
    private val claude = AiProvider.CLAUDE.endpoint

    @Test fun `sheet urls and redirects enforce the google boundary`() {
        val share = "https://docs.google.com:443/spreadsheets/d/sheet/edit#gid=42"
        assertEquals("https://docs.google.com/spreadsheets/d/sheet/export?format=csv&gid=42", SheetReply.csvUrl(share))
        assertTrue(SheetReply.redirectAllowed("https://doc-test-sheets.googleusercontent.com:443/export"))
        for (url in listOf(
            "http://docs.google.com/spreadsheets/d/sheet",
            "https://docs.google.com:8443/spreadsheets/d/sheet",
            "https://docs.google.com.example.invalid/spreadsheets/d/sheet",
            "https://user@docs.google.com/spreadsheets/d/sheet",
            "https://docs.google.com/spreadsheets/../document/d/example",
            "https://docs.google.com/spreadsheets/%2e%2e/document/d/example",
        )) {
            assertFalse(url, SheetReply.validUrl(url))
        }
        for (url in listOf(
            "http://doc-test-sheets.googleusercontent.com/export",
            "https://doc-test-sheets.googleusercontent.com:8443/export",
            "https://doc-test-sheets.googleusercontent.com.example.invalid/export",
            "//doc-test-sheets.googleusercontent.com/export",
            "/export",
        )) {
            assertFalse(url, SheetReply.redirectAllowed(url))
        }
    }

    @Test fun `quoted sheet cells and provider replies preserve multilingual text`() {
        val messages = listOf("שלום, עולם", "مرحبا \"بكم\"", "Hello\r\nשלום\nمرحبا 😊", "[text] {braces} \\ path")
        for (message in messages) {
            val cell = "\"" + message.replace("\"", "\"\"") + "\""
            assertEquals(message, SheetReply.find(SheetReply.rows("keyword,reply\r\nhello,$cell"), "HELLO"))
            assertEquals(listOf(message), WebReply.parse(webAnswer(message)))
            assertEquals(message, AiReply.parse(openAiAnswer(message)))
            assertEquals(message, AiReply.parse(claudeAnswer(message), claude))
        }
    }

    @Test fun `all reply sources reject unsafe controls embedded in text`() {
        val controls = (0..31) + (127..159)
        for (code in controls.filterNot { it in listOf(9, 10, 13) }) {
            val message = "hello${code.toChar()}world"
            assertEquals("CSV control $code", emptyList<SheetReply.Row>(), SheetReply.rows("hello,\"$message\""))
            assertEquals("Web control $code", emptyList<String>(), WebReply.parse(webAnswer(message)))
            assertNull("Chat completions control $code", AiReply.parse(openAiAnswer(message)))
            assertNull("Messages control $code", AiReply.parse(claudeAnswer(message), claude))
        }
    }

    @Test fun `truncated provider and webhook JSON returns no partial answer`() {
        val web = webAnswer("Text with ] and \"quotes\"")
        val chat = openAiAnswer("Reply with { and \\")
        val messages = claudeAnswer("مرحبا")
        for (end in web.indices) assertTrue("Webhook prefix $end", WebReply.parse(web.take(end)).isEmpty())
        for (end in chat.indices) assertNull("Chat prefix $end", AiReply.parse(chat.take(end)))
        for (end in messages.indices) assertNull("Messages prefix $end", AiReply.parse(messages.take(end), claude))
    }

    @Test fun `response size limits accept a complete body at the boundary`() {
        val web = webAnswer("hello").padEnd(WebReply.MAX_RESPONSE_BYTES)
        val chat = openAiAnswer("hello").padEnd(AiReply.MAX_RESPONSE_BYTES)
        val sheet = "hello," + "x".repeat(SheetReply.MAX_BYTES - "hello,".length)
        assertEquals(listOf("hello"), WebReply.parse(web))
        assertTrue(WebReply.parse(web + " ").isEmpty())
        assertEquals("hello", AiReply.parse(chat))
        assertNull(AiReply.parse(chat + " "))
        assertEquals(Rule.MAX_REPLY, SheetReply.rows(sheet).single().reply.length)
        assertTrue(SheetReply.rows(sheet + "x").isEmpty())
    }

    @Test fun `webhook and log payloads bound notification metadata at serialization`() {
        val value = "שלום \"مرحبا\"\n".repeat(Rule.MAX_NAME_ENTRY)
        val payloads = listOf(
            WebReply.payload(value, value, value, value, 7L, value),
            WebReply.logPayload(value, value, value, value, value, value, 7L),
        )
        for (payload in payloads) {
            val fields = Json.parseToJsonElement(payload).jsonObject
            for (field in listOf("sender", "group", "number")) {
                assertEquals(field, value.take(Rule.MAX_NAME_ENTRY), fields.getValue(field).jsonPrimitive.content)
            }
            assertEquals(value.take(Rule.MAX_NAME), fields.getValue("rule").jsonPrimitive.content)
            assertEquals("true", fields.getValue("isGroup").jsonPrimitive.content)
        }
    }

    @Test fun `invalid credentials fail before either provider protocol can send`() {
        for (endpoint in listOf("https://provider.invalid/v1/chat/completions", "https://provider.invalid/v1/messages")) {
            for (key in listOf("", "two words", "key\ttab", "key\r\n", "clé", "x".repeat(AiReply.MAX_KEY + 1))) {
                val probe = WebClient.probe(endpoint, key, "{}")
                assertNull(probe.code)
                assertEquals(AiReply.Problem.KEY, AiReply.problem(probe))
            }
            assertTrue(AiReply.ready("x".repeat(AiReply.MAX_KEY), endpoint, "model", "instructions"))
        }
    }

    private fun webAnswer(text: String) = """{"reply":${JsonPrimitive(text)}}"""

    private fun openAiAnswer(text: String) = """{"choices":[{"message":{"content":${JsonPrimitive(text)}}}]}"""

    private fun claudeAnswer(text: String) = """{"content":[{"type":"text","text":${JsonPrimitive(text)}}]}"""
}
