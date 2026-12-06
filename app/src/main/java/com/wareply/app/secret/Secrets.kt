// Seals and opens short secrets kept in app storage. On the phone the key is the Keystore key; tests
// hand in a plain JDK key, so storage that holds secrets is tested without a device.
package com.wareply.app.secret

import javax.crypto.SecretKey

interface Secrets {
    /** The sealed text, or null when nothing can be sealed. A secret that cannot be sealed is not stored at all. */
    fun seal(plain: String): String?

    /** The secret, or null when [sealed] cannot be opened (damaged, or sealed with another key). */
    fun open(sealed: String): String?
}

/** Secrets sealed with [key]. */
class KeySecrets(private val key: SecretKey) : Secrets {
    override fun seal(plain: String): String? = SecretBox.seal(key, plain)

    override fun open(sealed: String): String? = SecretBox.open(key, sealed)
}

/** Secrets sealed with the app's Keystore key. On a phone whose Keystore is unusable nothing is sealed. */
object KeystoreSecrets : Secrets {
    override fun seal(plain: String): String? = KeystoreKey.get()?.let { SecretBox.seal(it, plain) }

    override fun open(sealed: String): String? = KeystoreKey.get()?.let { SecretBox.open(it, sealed) }
}
