// The AES key that seals the AI key. It lives in the Android Keystore and cannot be exported.
package com.wareply.app.secret

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

internal object KeystoreKey {
    private const val ALIAS = "wareply_secrets"

    /** The key, created on first use. Null when this phone's Keystore is not usable. */
    @Synchronized
    fun get(): SecretKey? =
        try {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getKey(ALIAS, null) as? SecretKey) ?: create()
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: java.io.IOException) {
            null
        } catch (_: RuntimeException) {
            // Some phones throw unchecked errors from a damaged Keystore.
            null
        }

    private fun create(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(spec) }.generateKey()
    }
}
