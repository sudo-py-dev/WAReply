package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiHelpTest {
    @Test fun `every named company has a key page and a custom address has none`() {
        AiProvider.entries.filter { it != AiProvider.CUSTOM }.forEach { assertNotNull(it.name, AiHelp.keyPage(it)) }
        assertNull(AiHelp.keyPage(AiProvider.CUSTOM))
        assertNull(AiHelp.keyUrl(AiProvider.CUSTOM))
    }

    @Test fun `key pages are https and have a path`() {
        AiProvider.entries.mapNotNull { AiHelp.keyUrl(it) }.forEach { url ->
            assertTrue(url, WebReply.validUrl(url))
            assertTrue(url, url.removePrefix("https://").contains('/'))
        }
    }

    @Test fun `the page belongs to the company the provider talks to`() {
        assertEquals("https://platform.openai.com/api-keys", AiHelp.keyUrl(AiProvider.OPENAI))
    }
}
