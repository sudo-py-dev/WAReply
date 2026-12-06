// Web headers often hold a server token: they are sealed under their own key, never kept in the rules text.
package com.wareply.app.rules

import com.wareply.app.secret.KeySecrets
import com.wareply.app.secret.Secrets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.KeyGenerator

class SealedHeadersTest {
    private val secrets = KeySecrets(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
    private val token = "Authorization: Bearer s3cret-token"
    private val web = Rule(id = "web", trigger = "hi", replies = listOf("yo"), webUrl = "https://example.com/hook", webHeaders = token)
    private val plain = Rule(id = "plain", trigger = "hours", replies = listOf("9-5"))

    /** Every stored value, so no test can miss a key that still holds the token. */
    private fun stored(preferences: FakePreferences): String = preferences.all.values.joinToString("\n")

    @Test fun `saved headers come back but never sit in storage in the clear`() {
        val preferences = FakePreferences()
        RuleStore(preferences, secrets).saveRules(listOf(web, plain))
        assertFalse(stored(preferences).contains("s3cret"))
        assertEquals(listOf(web, plain), RuleStore(preferences, secrets).read().rules)
    }

    @Test fun `headers saved by an older version are sealed once on first read`() {
        val preferences = FakePreferences()
        preferences.edit().putString(RULES_KEY, RuleStore.encode(listOf(web, plain))).putBoolean("enabled", true).commit()
        assertEquals(listOf(web, plain), RuleStore(preferences, secrets).read().rules)
        assertFalse(stored(preferences).contains("s3cret"))
        // Read again by a new store, as after a restart.
        assertEquals(listOf(web, plain), RuleStore(preferences, secrets).read().rules)
    }

    @Test fun `when nothing can be sealed the headers are dropped, not stored in the clear`() {
        val broken = object : Secrets {
            override fun seal(plain: String): String? = null
            override fun open(sealed: String): String? = null
        }
        val preferences = FakePreferences()
        preferences.edit().putString(RULES_KEY, RuleStore.encode(listOf(web))).commit()
        RuleStore(preferences, broken).read()
        assertFalse(stored(preferences).contains("s3cret"))
        assertEquals("", RuleStore(preferences, broken).read().rules.single().webHeaders)
        assertEquals("https://example.com/hook", RuleStore(preferences, broken).read().rules.single().webUrl)
    }

    @Test fun `headers sealed with another key are not used`() {
        val preferences = FakePreferences()
        RuleStore(preferences, secrets).saveRules(listOf(web))
        val other = KeySecrets(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        assertEquals("", RuleStore(preferences, other).read().rules.single().webHeaders)
    }

    @Test fun `removing the headers or the rule removes the sealed copy`() {
        val preferences = FakePreferences()
        val store = RuleStore(preferences, secrets)
        store.saveRules(listOf(web, plain))
        assertNotNull(preferences.getString(HEADERS_KEY, null))
        store.saveRules(listOf(web.copy(webHeaders = ""), plain))
        assertNull(preferences.getString(HEADERS_KEY, null))
        store.saveRules(listOf(web))
        store.saveRules(listOf(plain))
        assertNull(preferences.getString(HEADERS_KEY, null))
    }

    @Test fun `only rules with headers are sealed, keyed by rule`() {
        assertEquals(mapOf("web" to token), RuleStore.headersOf(listOf(web, plain)))
        val back = RuleStore.withHeaders(listOf(web.copy(webHeaders = ""), plain), mapOf("web" to token, "gone" to "X: 1"))
        assertEquals(listOf(web, plain), back)
    }

    companion object {
        const val RULES_KEY = "rules_v2"
        const val HEADERS_KEY = "web_headers_sealed"
    }
}
