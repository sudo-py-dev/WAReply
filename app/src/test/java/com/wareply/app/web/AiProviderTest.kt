// Each provider must be recognised by its address and get the request its API expects.
package com.wareply.app.web

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProviderTest {
    @Test fun `every preset address is valid and detected as itself`() {
        AiProvider.entries.filter { it != AiProvider.CUSTOM }.forEach {
            assertTrue(it.name, WebReply.validUrl(it.endpoint))
            assertEquals(it.name, it, AiProvider.detect(it.endpoint))
        }
    }

    @Test fun `unknown addresses are custom`() {
        assertEquals(AiProvider.CUSTOM, AiProvider.detect("https://llm.example.org/v1/chat/completions"))
        assertEquals(AiProvider.CUSTOM, AiProvider.detect(""))
        assertEquals(AiProvider.CUSTOM, AiProvider.detect("not a url"))
        assertEquals(AiProvider.CUSTOM, AiProvider.detect("https://api.openai.com.evil.example/v1"))
    }

    @Test fun `only Claude style addresses use the messages format`() {
        assertEquals(AiProtocol.ANTHROPIC, AiProvider.protocolOf(AiProvider.CLAUDE.endpoint))
        assertEquals(AiProtocol.ANTHROPIC, AiProvider.protocolOf("https://proxy.example.org/v1/messages"))
        assertEquals(AiProtocol.OPENAI, AiProvider.protocolOf(AiProvider.OPENAI.endpoint))
        assertEquals(AiProtocol.OPENAI, AiProvider.protocolOf(AiProvider.GEMINI.endpoint))
        assertEquals(AiProtocol.OPENAI, AiProvider.protocolOf("https://llm.example.org/v1/chat/completions"))
    }

    @Test fun `bearer token or key header by protocol`() {
        assertEquals(listOf("Authorization" to "Bearer abc"), AiReply.headers(AiProvider.GROQ.endpoint, " abc "))
        val claude = AiReply.headers(AiProvider.CLAUDE.endpoint, "abc").toMap()
        assertEquals("abc", claude["x-api-key"])
        assertTrue(claude.getValue("anthropic-version").isNotBlank())
        assertFalse(claude.containsKey("Authorization"))
    }

    @Test fun `Claude request puts the instructions in system and has no system message`() {
        val root = Json.parseToJsonElement(AiReply.requestBody("m", "Be brief", "hi", AiProvider.CLAUDE.endpoint)).jsonObject
        assertTrue(root["system"]!!.jsonPrimitive.content.endsWith("Be brief"))
        assertEquals(AiReply.MAX_TOKENS, root["max_tokens"]!!.jsonPrimitive.content.toInt())
        val messages = root["messages"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("user"), messages.map { it["role"]!!.jsonPrimitive.content })
        assertEquals("hi", messages[0]["content"]!!.jsonPrimitive.content)
    }

    @Test fun `only OpenAI gets the completion token field`() {
        val other = Json.parseToJsonElement(AiReply.requestBody("m", "p", "hi", AiProvider.GROQ.endpoint)).jsonObject
        assertTrue(other.containsKey("max_tokens"))
        assertFalse(other.containsKey("max_completion_tokens"))
        val openai = Json.parseToJsonElement(AiReply.requestBody("m", "p", "hi", AiProvider.OPENAI.endpoint)).jsonObject
        assertTrue(openai.containsKey("max_completion_tokens"))
        assertFalse(openai.containsKey("max_tokens"))
    }

    @Test fun `Claude answer joins the text blocks and skips the rest`() {
        val body = """{"content":[{"type":"thinking","thinking":"hmm"},{"type":"text","text":" Hello "},{"type":"text","text":"there"}]}"""
        assertEquals("Hello there", AiReply.parse(body, AiProvider.CLAUDE.endpoint))
        assertNull(AiReply.parse("""{"content":[{"type":"thinking","thinking":"x"}]}""", AiProvider.CLAUDE.endpoint))
        assertNull(AiReply.parse("""{"content":"x"}""", AiProvider.CLAUDE.endpoint))
        assertNull(AiReply.parse("""{"choices":[{"message":{"content":"x"}}]}""", AiProvider.CLAUDE.endpoint))
        assertNull(AiReply.parse("""{"content":[{"type":"text","text":"x"}]}""", AiProvider.OPENAI.endpoint))
    }

    @Test fun `failures are explained in terms the user can act on`() {
        fun problem(code: Int?, text: String? = null) = AiReply.problem(AiReply.Probe(code, text))
        assertNull(problem(200, "ok"))
        assertEquals(AiReply.Problem.ANSWER, problem(200))
        assertEquals(AiReply.Problem.OFFLINE, problem(null))
        assertEquals(AiReply.Problem.KEY, problem(401))
        assertEquals(AiReply.Problem.KEY, problem(403))
        assertEquals(AiReply.Problem.MODEL_OR_ADDRESS, problem(404))
        assertEquals(AiReply.Problem.MODEL_OR_ADDRESS, problem(400))
        assertEquals(AiReply.Problem.LIMIT, problem(429))
        assertEquals(AiReply.Problem.SERVER, problem(500))
        assertEquals(AiReply.Problem.SERVER, problem(302))
    }
}
