package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiKeyBindingTest {
    @Test fun `a different HTTPS port requires its own key`() {
        val default = "https://api.openai.com/v1"
        val explicitDefault = "https://api.openai.com:443/v1"
        val alternate = "https://api.openai.com:8443/v1"

        assertFalse(AiKeyBinding.dropsKey(default, explicitDefault))
        assertTrue(AiKeyBinding.dropsKey(default, alternate))
        assertFalse(AiKeyBinding.usable(AiKeyBinding.originKey(default), alternate))
        assertTrue(AiKeyBinding.usable(AiKeyBinding.originKey(alternate), alternate))
    }

    @Test fun `a key is usable only on the host it was entered for`() {
        assertTrue(AiKeyBinding.usable("api.openai.com", "https://api.openai.com/v1/chat/completions"))
        assertTrue(AiKeyBinding.usable("api.openai.com", "https://API.OPENAI.COM/other"))
        assertFalse(AiKeyBinding.usable("api.openai.com", "https://api.evil.example/v1"))
        assertFalse(AiKeyBinding.usable("api.openai.com", "https://api.openai.com.evil.example/v1"))
    }

    @Test fun `an unbound key or a bad address is never usable`() {
        assertFalse(AiKeyBinding.usable(null, "https://api.openai.com/v1"))
        assertFalse(AiKeyBinding.usable("", "not a url"))
        assertFalse(AiKeyBinding.usable("api.openai.com", ""))
    }

    @Test fun `a host change drops the key and a path change does not`() {
        assertTrue(AiKeyBinding.dropsKey("https://api.openai.com/v1/a", "https://api.groq.com/v1/a"))
        assertFalse(AiKeyBinding.dropsKey("https://api.openai.com/v1/a", "https://api.openai.com/v1/b"))
        assertTrue(AiKeyBinding.dropsKey("https://api.openai.com/v1", "https://"))
    }

    @Test fun `hosts are lower case`() {
        assertEquals("api.openai.com", AiKeyBinding.hostOf("https://Api.OpenAI.com/x"))
        assertEquals("", AiKeyBinding.hostOf("::"))
    }
}
