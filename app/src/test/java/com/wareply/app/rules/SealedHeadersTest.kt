// Web headers often hold a server token: they are sealed under their own key, never kept in the rules text.
package com.wareply.app.rules

import com.wareply.app.secret.KeySecrets
import com.wareply.app.secret.Secrets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun `a failed migration preserves legacy data and retries later`() {
        val broken = object : Secrets {
            override fun seal(plain: String): String? = null
            override fun open(sealed: String): String? = null
        }
        val preferences = FakePreferences()
        preferences.edit().putString(RULES_KEY, RuleStore.encode(listOf(web))).commit()
        val store = RuleStore(preferences, broken)
        assertEquals(listOf(web), store.read().rules)
        assertNull(store.saveRules(listOf(web, plain)))
        assertTrue(stored(preferences).contains("s3cret"))
        assertEquals(listOf(web), RuleStore(preferences, secrets).read().rules)
        assertFalse(stored(preferences).contains("s3cret"))
    }

    @Test fun `a failed seal leaves the saved rules and ciphertext intact`() {
        val broken = object : Secrets {
            override fun seal(plain: String): String? = null
            override fun open(sealed: String) = secrets.open(sealed)
        }
        val preferences = FakePreferences()
        RuleStore(preferences, secrets).saveRules(listOf(web))
        val before = preferences.all
        assertNull(RuleStore(preferences, broken).saveRules(listOf(web, plain)))
        assertEquals(before, preferences.all)
    }

    @Test fun `unreadable headers survive edits and the master switch can still be turned off`() {
        val preferences = FakePreferences()
        val original = RuleStore(preferences, secrets)
        original.saveRules(listOf(web))
        original.setEnabled(true)
        val other = KeySecrets(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val store = RuleStore(preferences, other)
        val rules = store.read().rules
        assertEquals("", rules.single().webHeaders)
        assertNull(store.saveRules(rules + plain))
        assertFalse(requireNotNull(store.setEnabled(false)).enabled)
        assertEquals(listOf(web), original.read().rules)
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
