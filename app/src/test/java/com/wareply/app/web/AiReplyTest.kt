package com.wareply.app.web

import com.wareply.app.rules.Rule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReplyTest {
    @Test fun `invalid key fails locally before contacting the provider`() {
        val result = WebClient.probe("https://example.invalid", "key\r\nextra", "{}")
        assertEquals(AiReply.Problem.KEY, AiReply.problem(result))
    }
    private val ok = "https://api.example.com/v1/chat/completions"

    @Test fun `needs key model instructions and a valid address`() {
        assertTrue(AiReply.ready("k", ok, "m", "Answer as a shop"))
        assertFalse(AiReply.ready("", ok, "m", "p"))
        assertFalse(AiReply.ready("  ", ok, "m", "p"))
        assertFalse(AiReply.ready("k", ok, "", "p"))
        assertFalse(AiReply.ready("k", ok, "m", ""))
        assertFalse(AiReply.ready("k", ok, "m", "   "))
        assertFalse(AiReply.ready("k", "http://api.example.com/v1", "m", "p"))
        assertFalse(AiReply.ready("k", "", "m", "p"))
    }

    @Test fun `default endpoint is valid`() {
        assertTrue(WebReply.validUrl(AiReply.DEFAULT_ENDPOINT))
        assertTrue(AiReply.DEFAULT_MODEL.isNotBlank())
    }

    @Test fun `request has the guard, the instructions and the message in separate roles`() {
        val root = Json.parseToJsonElement(AiReply.requestBody(" m1 ", " Be brief ", "hello \"x\"")).jsonObject
        assertEquals("m1", root["model"]!!.jsonPrimitive.content)
        assertEquals(AiReply.MAX_TOKENS, root["max_completion_tokens"]!!.jsonPrimitive.content.toInt())
        val messages = root["messages"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("system", "user"), messages.map { it["role"]!!.jsonPrimitive.content })
        val system = messages[0]["content"]!!.jsonPrimitive.content
        assertTrue(system.contains("untrusted"))
        assertTrue(system.endsWith("Be brief"))
        assertEquals("hello \"x\"", messages[1]["content"]!!.jsonPrimitive.content)
    }

    @Test fun `request cuts long instructions and messages`() {
        val root = Json.parseToJsonElement(
            AiReply.requestBody("m", "p".repeat(AiReply.MAX_PROMPT + 50), "x".repeat(Rule.MAX_MESSAGE + 50)),
        ).jsonObject
        val messages = root["messages"]!!.jsonArray.map { it.jsonObject["content"]!!.jsonPrimitive.content }
        assertTrue(messages[0].endsWith("p".repeat(AiReply.MAX_PROMPT)))
        assertFalse(messages[0].endsWith("p".repeat(AiReply.MAX_PROMPT + 1)))
        assertEquals(Rule.MAX_MESSAGE, messages[1].length)
    }

    @Test fun `answer is read from the first choice`() {
        assertEquals("Hi!", AiReply.parse("""{"choices":[{"message":{"role":"assistant","content":" Hi! "}},{"message":{"content":"no"}}]}"""))
    }

    @Test fun `long answer is cut`() {
        val text = "w".repeat(Rule.MAX_REPLY + 30)
        assertEquals(Rule.MAX_REPLY, AiReply.parse("""{"choices":[{"message":{"content":"$text"}}]}""")!!.length)
    }

    @Test fun `odd answers give null`() {
        assertNull(AiReply.parse(""))
        assertNull(AiReply.parse("not json"))
        assertNull(AiReply.parse("[]"))
        assertNull(AiReply.parse("{}"))
        assertNull(AiReply.parse("""{"choices":[]}"""))
        assertNull(AiReply.parse("""{"choices":["x"]}"""))
        assertNull(AiReply.parse("""{"choices":[{"message":{}}]}"""))
        assertNull(AiReply.parse("""{"choices":[{"message":{"content":null}}]}"""))
        assertNull(AiReply.parse("""{"choices":[{"message":{"content":42}}]}"""))
        assertNull(AiReply.parse("""{"choices":[{"message":{"content":"   "}}]}"""))
        assertNull(AiReply.parse("""{"error":{"message":"bad key"}}"""))
        assertNull(AiReply.parse("""{"choices":[{"message":{"content":"${"z".repeat(AiReply.MAX_RESPONSE_BYTES)}"}}]}"""))
    }
}
