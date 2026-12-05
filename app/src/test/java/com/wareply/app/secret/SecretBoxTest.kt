// The sealed text must round-trip, differ every time, and refuse anything changed or foreign.
package com.wareply.app.secret

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class SecretBoxTest {
    private fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val key = newKey()

    @Test fun roundTrips() {
        val secret = "sk-test-1234567890 ünï"
        val sealed = requireNotNull(SecretBox.seal(key, secret))
        assertFalse(sealed.contains("sk-test"))
        assertEquals(secret, SecretBox.open(key, sealed))
    }

    @Test fun eachSealIsDifferent() {
        assertNotEquals(SecretBox.seal(key, "same"), SecretBox.seal(key, "same"))
    }

    @Test fun anotherKeyCannotOpenIt() {
        assertNull(SecretBox.open(newKey(), requireNotNull(SecretBox.seal(key, "secret"))))
    }

    @Test fun aChangedTextIsRefused() {
        val sealed = requireNotNull(SecretBox.seal(key, "secret"))
        val parts = sealed.split(':')
        val flipped = parts[2].let { (if (it[0] == 'A') "B" else "A") + it.drop(1) }
        assertNull(SecretBox.open(key, "${parts[0]}:${parts[1]}:$flipped"))
    }

    @Test fun foreignOrBrokenTextIsRefused() {
        listOf("", "secret", "v2:a:b", "v1:a", "v1:!!!:???", "v1::", "v1:AAAA:AAAA", "v1:AAAAAAAAAAAAAAAA:AAAA").forEach {
            assertNull(it, SecretBox.open(key, it))
        }
        assertNotNull(SecretBox.seal(key, ""))
    }
}
