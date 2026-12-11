// Remembers each provider's model list, so the settings page shows it at once while a fresh list
// downloads. A list is kept for one provider address and one key: another key or address never
// sees it, a failed lookup keeps the older list, and a fresh one is used without asking again.
package com.wareply.app.web

import java.security.MessageDigest

class ModelListCache(
    private val clock: () -> Long,
    private val load: (String) -> String?,
    private val store: (String, String) -> Unit,
) {
    /** A remembered list and when it was fetched, in epoch milliseconds. */
    class Entry(val at: Long, val models: List<String>)

    /** The remembered list for [endpoint] and [key], or null when none was kept or it was tampered with. Never throws. */
    fun models(endpoint: String, key: String): Entry? = decode(load(name(endpoint, key)))

    /** True while [entry] is new enough to use without asking the provider again. */
    fun isFresh(entry: Entry): Boolean = clock() - entry.at in 0 until CACHE_MS

    /** Keep a freshly listed [models] for [endpoint] and [key]. An empty list clears nothing and keeps nothing. */
    fun remember(endpoint: String, key: String, models: List<String>) {
        if (models.isEmpty()) return
        val text = buildString {
            append(clock()).append('\n')
            models.take(AiModels.MAX_MODELS).forEach { append(it).append('\n') }
        }
        store(name(endpoint, key), text)
    }

    // The storage key says which address and key a list belongs to without keeping the key itself.
    private fun name(endpoint: String, key: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$endpoint\n$key".toByteArray(Charsets.UTF_8))
        return PREFIX + digest.joinToString("") { "%02x".format(it) }.take(HASH_CHARS)
    }

    private fun decode(text: String?): Entry? {
        val lines = text?.split('\n')?.filter { it.isNotEmpty() } ?: return null
        val at = lines.firstOrNull()?.takeIf { it.length <= MAX_TIME_CHARS && it.all(Char::isDigit) }?.toLongOrNull() ?: return null
        val models = lines.drop(1)
        if (models.isEmpty() || models.size > AiModels.MAX_MODELS || models.any { !AiModels.validId(it) }) return null
        return Entry(at, models)
    }

    companion object {
        /** How long a remembered list is used without asking the provider again. */
        const val CACHE_MS = 60 * 60 * 1000L
        private const val PREFIX = "ai_models:"
        private const val HASH_CHARS = 32
        private const val MAX_TIME_CHARS = 15
    }
}
