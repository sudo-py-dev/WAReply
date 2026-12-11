// The remembered model lists: one per address and key, fresh for a while, and safe against
// odd stored text. A key itself is never written down.
package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListCacheTest {
    private var now = 1_000_000_000L
    private val stored = HashMap<String, String>()
    private val cache = ModelListCache({ now }, stored::get) { name, value -> stored[name] = value }

    @Test fun `a remembered list comes back for the same address and key`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a", "gpt-b"))
        val entry = cache.models(ENDPOINT, KEY)
        assertEquals(listOf("gpt-a", "gpt-b"), entry?.models)
        assertEquals(now, entry?.at)
    }

    @Test fun `another key or address never sees the list`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a"))
        assertNull(cache.models(ENDPOINT, "sk-other"))
        assertNull(cache.models("https://api.anthropic.com/v1/messages", KEY))
        assertNull(cache.models(ENDPOINT, ""))
    }

    @Test fun `a fresh entry is used without asking again, an old one is not`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a"))
        val entry = cache.models(ENDPOINT, KEY)!!
        assertTrue(cache.isFresh(entry))
        now += ModelListCache.CACHE_MS
        assertFalse(cache.isFresh(entry))
        assertEquals(listOf("gpt-a"), cache.models(ENDPOINT, KEY)?.models)
    }

    @Test fun `a new list replaces the older one`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a"))
        cache.remember(ENDPOINT, KEY, listOf("gpt-b", "gpt-c"))
        assertEquals(listOf("gpt-b", "gpt-c"), cache.models(ENDPOINT, KEY)?.models)
    }

    @Test fun `an empty list keeps nothing and clears nothing`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a"))
        cache.remember(ENDPOINT, KEY, emptyList())
        assertEquals(listOf("gpt-a"), cache.models(ENDPOINT, KEY)?.models)
        cache.remember("https://api.anthropic.com/v1/messages", KEY, emptyList())
        assertNull(cache.models("https://api.anthropic.com/v1/messages", KEY))
    }

    @Test fun `the remembered list is capped`() {
        cache.remember(ENDPOINT, KEY, (1..300).map { "m$it" })
        assertEquals(AiModels.MAX_MODELS, cache.models(ENDPOINT, KEY)?.models?.size)
    }

    @Test fun `odd stored text gives no list`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a"))
        val name = stored.keys.single()
        assertNull(ModelListCache({ now }, { "not a time\ngpt-a" }, { _, _ -> }).models(ENDPOINT, KEY))
        assertNull(ModelListCache({ now }, { "123\n" }, { _, _ -> }).models(ENDPOINT, KEY))
        assertNull(ModelListCache({ now }, { "123\nbad id" }, { _, _ -> }).models(ENDPOINT, KEY))
        assertNull(ModelListCache({ now }, { "123\n${"a".repeat(65)}" }, { _, _ -> }).models(ENDPOINT, KEY))
        stored[name] = "tampered"
        assertNull(cache.models(ENDPOINT, KEY))
    }

    @Test fun `the key itself is never written down`() {
        cache.remember(ENDPOINT, KEY, listOf("gpt-a"))
        assertTrue(stored.keys.all { it.startsWith("ai_models:") })
        assertTrue(stored.values.none { KEY in it })
    }

    private companion object {
        const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
        const val KEY = "gsk_test_key_123"
    }
}
