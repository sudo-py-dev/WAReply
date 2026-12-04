// Seals a short secret, such as an API key, with AES-GCM. The key itself never leaves the
// Android Keystore on a phone; the format and the cipher are plain JDK so tests run anywhere.
package com.wareply.app.secret

import java.security.GeneralSecurityException
import java.security.ProviderException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SecretBox {
    private const val PREFIX = "v1"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128
    private const val IV_BYTES = 12

    /** "v1:iv:ciphertext", both parts Base64. A fresh random iv for every call. */
    fun seal(key: SecretKey, plain: String): String? =
        try {
            val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key) }
            val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            "$PREFIX:${encode(cipher.iv)}:${encode(data)}"
        } catch (_: GeneralSecurityException) {
            null
        }

    /** The secret, or null when the text is not ours, was changed, or the key is another one. */
    fun open(key: SecretKey, sealed: String): String? {
        val parts = sealed.split(':')
        if (parts.size != 3 || parts[0] != PREFIX) return null
        return try {
            val iv = decode(parts[1])
            val data = decode(parts[2])
            // Damaged text with a short nonce or no room for the tag is refused before the cipher sees
            // it: some providers throw an unchecked ProviderException for it instead of a security error.
            if (iv.size != IV_BYTES || data.size < TAG_BITS / 8) return null
            val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv)) }
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: ProviderException) {
            null
        }
    }

    private fun encode(bytes: ByteArray) = Base64.getEncoder().withoutPadding().encodeToString(bytes)
    private fun decode(text: String) = Base64.getDecoder().decode(text)
}
