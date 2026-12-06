// The model list must be found next to the chat address, and a hostile or odd answer must give no names.
package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelsTest {
    @Test fun `every preset has a model list address next to its chat address`() {
        val expected = mapOf(
            AiProvider.OPENAI to "https://api.openai.com/v1/models",
            AiProvider.CLAUDE to "https://api.anthropic.com/v1/models",
            AiProvider.GEMINI to "https://generativelanguage.googleapis.com/v1beta/openai/models",
            AiProvider.GROQ to "https://api.groq.com/openai/v1/models",
            AiProvider.MISTRAL to "https://api.mistral.ai/v1/models",
            AiProvider.DEEPSEEK to "https://api.deepseek.com/models",
            AiProvider.OPENROUTER to "https://openrouter.ai/api/v1/models",
        )
        expected.forEach { (provider, url) -> assertEquals(provider.name, url, AiProvider.modelsUrl(provider.endpoint)) }
    }

    @Test fun `a custom address works when it ends like a chat address and never over plain http`() {
        assertEquals("https://llm.example.org/v1/models", AiProvider.modelsUrl("https://llm.example.org/v1/chat/completions/"))
        assertNull(AiProvider.modelsUrl("https://llm.example.org/v1/other"))
        assertNull(AiProvider.modelsUrl("http://llm.example.org/v1/chat/completions"))
        assertNull(AiProvider.modelsUrl(""))
    }

    @Test fun `names are cleaned, sorted and free of repeats and non chat models`() {
        val body = """{"data":[{"id":"models/gemini-b"},{"id":"gpt-a"},{"id":"gpt-a"},{"id":"text-embedding-3"},{"id":"whisper-1"}]}"""
        assertEquals(listOf("gemini-b", "gpt-a"), AiModels.parse(body))
    }

    @Test fun `odd ids and shapes give no names`() {
        assertTrue(AiModels.parse("not json").isEmpty())
        assertTrue(AiModels.parse("[]").isEmpty())
        assertTrue(AiModels.parse("""{"data":"x"}""").isEmpty())
        assertTrue(AiModels.parse("""{"data":[{"id":5},{"id":"bad id"},{"id":"-lead"},{"id":"<b>"},{}]}""").isEmpty())
        assertTrue(AiModels.parse("""{"data":[{"id":"${"a".repeat(65)}"}]}""").isEmpty())
    }

    @Test fun `the list is capped`() {
        val body = """{"data":[${(1..300).joinToString(",") { """{"id":"m$it"}""" }}]}"""
        assertEquals(AiModels.MAX_MODELS, AiModels.parse(body).size)
    }

    @Test fun `a key that cannot be sent finds nothing`() {
        assertTrue(AiModels.list(AiProvider.OPENAI.endpoint, "").failed)
        assertTrue(AiModels.list("https://llm.example.org/other", "sk-test").failed)
    }
}
