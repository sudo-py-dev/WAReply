// The user's AI provider: address, model and the sealed key.
package com.wareply.app.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.wareply.app.appPreferences
import com.wareply.app.rules.Rule
import com.wareply.app.secret.KeystoreKey
import com.wareply.app.secret.SecretBox

class AiPrefs internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.appPreferences())

    /**
     * The user's own AI provider key. It is sealed with a Keystore key before it is stored, and is
     * never backed up or logged. A key saved by an older version is sealed the first time it is
     * read. When the Keystore is unusable the key is not stored at all, never stored in the clear.
     */
    internal data class AiConfig(val endpoint: String, val key: String, val model: String)

    internal fun aiConfig(): AiConfig = synchronized(aiLock) {
        AiConfig(aiEndpoint, aiKey, aiModel)
    }

    val aiKey: String
        get() = synchronized(aiLock) {
            val key = KeystoreKey.get()
            val sealed = preferences.getString(AI_KEY_SEALED, null)
            val plain = if (sealed != null) {
                key?.let { SecretBox.open(it, sealed) }.orEmpty()
            } else {
                val legacy = preferences.getString(AI_KEY, null) ?: return@synchronized ""
                val moved = key?.let { SecretBox.seal(it, legacy) }
                preferences.edit {
                    remove(AI_KEY)
                    if (moved != null) putString(AI_KEY_SEALED, moved)
                }
                if (moved != null) legacy else ""
            }
            if (plain.isEmpty()) return@synchronized ""
            // A key saved before keys were bound to a host belongs to the address in use now.
            val bound = preferences.getString(AI_KEY_HOST, null)
                ?: AiKeyBinding.hostOf(aiEndpoint).also { preferences.edit { putString(AI_KEY_HOST, it) } }
            if (AiKeyBinding.usable(bound, aiEndpoint)) plain else ""
        }

    /** Whether the key was cleared or could be sealed and saved. Never stores the key in the clear. */
    internal fun saveAiKey(value: String): Boolean = synchronized(aiLock) {
        val plain = value.trim().take(AiReply.MAX_KEY)
        val sealed = if (plain.isEmpty()) null else KeystoreKey.get()?.let { SecretBox.seal(it, plain) }
        preferences.edit {
            remove(AI_KEY)
            if (sealed == null) {
                remove(AI_KEY_SEALED)
                remove(AI_KEY_HOST)
            } else {
                putString(AI_KEY_SEALED, sealed)
                putString(AI_KEY_HOST, AiKeyBinding.originKey(aiEndpoint))
            }
        }
        plain.isEmpty() || sealed != null
    }

    /** Remembers the model list each provider address and key answered, so the settings page shows it at once. */
    internal val aiModelsCache: ModelListCache
        get() = ModelListCache(
            clock = { System.currentTimeMillis() },
            load = { preferences.getString(it, null) },
            store = { name, value -> preferences.edit { putString(name, value) } },
        )

    var aiModel: String
        get() = preferences.getString(AI_MODEL, null)?.takeIf { it.isNotBlank() } ?: AiReply.DEFAULT_MODEL
        set(value) = synchronized(aiLock) {
            preferences.edit { putString(AI_MODEL, value.trim().take(AiReply.MAX_MODEL)) }
        }

    var aiEndpoint: String
        get() = preferences.getString(AI_ENDPOINT, null)?.takeIf { it.isNotBlank() } ?: AiReply.DEFAULT_ENDPOINT
        set(value) = synchronized(aiLock) {
            val next = value.trim().take(Rule.MAX_URL)
            // The key was entered for one host. Another host never receives it.
            val drop = AiKeyBinding.dropsKey(aiEndpoint, next)
            preferences.edit {
                putString(AI_ENDPOINT, next)
                if (drop) {
                    remove(AI_KEY)
                    remove(AI_KEY_SEALED)
                    remove(AI_KEY_HOST)
                }
            }
        }

    private companion object {
        val aiLock = Any()
        const val AI_KEY = "ai_key"
        const val AI_KEY_SEALED = "ai_key_sealed"
        const val AI_KEY_HOST = "ai_key_host"
        const val AI_MODEL = "ai_model"
        const val AI_ENDPOINT = "ai_endpoint"
    }
}
