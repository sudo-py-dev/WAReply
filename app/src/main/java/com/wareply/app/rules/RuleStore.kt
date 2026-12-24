// Keeps the rules and the automation switch in private app storage.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import com.wareply.app.secret.KeystoreSecrets
import com.wareply.app.secret.Secrets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RuleSettings(val rules: List<Rule> = emptyList(), val enabled: Boolean = false)

/**
 * Web headers often hold a server token, so they are never part of the rules text: they are sealed with [secrets] under their
 * own key, like the AI key. A rules write that cannot preserve the headers is refused.
 */
class RuleStore internal constructor(
    private val preferences: SharedPreferences,
    private val secrets: Secrets = KeystoreSecrets,
) {
    constructor(context: Context) : this(context.getSharedPreferences("reply_rule", Context.MODE_PRIVATE))

    private var cachedSource: String? = null
    private var cachedSealed: String? = null
    private var cached = RuleJson.Decoded(emptyList(), lost = false)

    /** The rules text still holds headers in the clear, as saved before headers were sealed. */
    private var plainHeaders = false
    private var headersUnavailable = false

    private var changeListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    internal fun addChangeListener(onChange: () -> Unit) {
        removeChangeListener()
        changeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == RuleStore.KEY_ENABLED || key == RuleStore.KEY_RULES || key == null) onChange()
        }.also(preferences::registerOnSharedPreferenceChangeListener)
    }

    internal fun removeChangeListener() {
        changeListener?.let(preferences::unregisterOnSharedPreferenceChangeListener)
        changeListener = null
    }

    fun read(): RuleSettings = synchronized(RuleStore.LOCK) { readLocked() }

    internal fun snapshot(): Pair<RuleSettings, Long> = synchronized(RuleStore.LOCK) {
        readLocked() to RuleStore.revision.value
    }

    internal fun isCurrent(savedRevision: Long): Boolean = synchronized(RuleStore.LOCK) {
        RuleStore.revision.value == savedRevision
    }

    /** Orders the final delivery attempt with app-controlled rule and automation writes. */
    internal fun deliverIfCurrent(savedRevision: Long, send: () -> Boolean): Boolean = synchronized(RuleStore.LOCK) {
        RuleStore.revision.value == savedRevision && send()
    }

    private fun readLocked(): RuleSettings {
        val source = preferences.getString(RuleStore.KEY_RULES, null)
        val sealed = preferences.getString(RuleStore.KEY_HEADERS, null)
        if (source != cachedSource || sealed != cachedSealed || headersUnavailable) load(source, sealed)
        if (!preferences.getBoolean(RuleStore.KEY_WHO_REVIEWED, false)) reviewWhoOnce()
        if (plainHeaders) sealHeadersOnce()
        return RuleSettings(cached.rules, preferences.getBoolean(RuleStore.KEY_ENABLED, false) && cached.rules.isNotEmpty())
    }

    private fun load(source: String?, sealed: String?) {
        val decoded = source?.let(RuleJson::decodeStored) ?: RuleJson.Decoded(emptyList(), lost = false)
        plainHeaders = decoded.rules.any { it.webHeaders.isNotEmpty() }
        val opened = sealed?.let(secrets::open)?.let(RuleJson::decodeHeaders)
        headersUnavailable = sealed != null && opened == null
        cached = decoded.copy(rules = RuleJson.withHeaders(decoded.rules, opened.orEmpty()))
        cachedSource = source
        cachedSealed = sealed
    }

    private fun reload() = load(preferences.getString(RuleStore.KEY_RULES, null), preferences.getString(RuleStore.KEY_HEADERS, null))

    /** [editor] with [rules] written: the rules text without headers, and the headers sealed under their own key. */
    private fun putRules(editor: SharedPreferences.Editor, rules: List<Rule>): SharedPreferences.Editor? {
        if (headersUnavailable) return null
        val headers = RuleJson.headersOf(rules)
        val sealed = if (headers.isEmpty()) null else secrets.seal(RuleJson.json.encodeToString(RuleJson.HEADER_MAP, headers)) ?: return null
        editor.putString(RuleStore.KEY_RULES, RuleJson.encode(rules.map { it.copy(webHeaders = "") }))
        return if (sealed == null) editor.remove(RuleStore.KEY_HEADERS) else editor.putString(RuleStore.KEY_HEADERS, sealed)
    }

    /**
     * Moves headers that an older version kept in the rules text under the sealed key, once. Like [reviewWhoOnce] it waits
     * while part of the stored text did not load, and the next save that keeps that text aside seals them.
     */
    // commit() on purpose: the clear text must stay until the sealed copy was written with it.
    @SuppressLint("UseKtx", "ApplySharedPref")
    private fun sealHeadersOnce() {
        if (cached.lost) return
        if (putRules(preferences.edit(), cached.rules)?.commit() == true) reload()
    }

    /**
     * Runs [WhoReview] once over the stored rules. When part of the stored text did not load it waits: writing the readable
     * part alone would drop the rest, and the normal save path keeps that text aside first.
     */
    // commit() on purpose: the flag must not be set unless the marked rules were written with it.
    @SuppressLint("UseKtx", "ApplySharedPref")
    private fun reviewWhoOnce() {
        val marked = WhoReview.mark(cached.rules)
        if (marked == cached.rules) {
            preferences.edit().putBoolean(RuleStore.KEY_WHO_REVIEWED, true).commit()
            return
        }
        if (cached.lost) return
        if (putRules(preferences.edit(), marked)?.putBoolean(RuleStore.KEY_WHO_REVIEWED, true)?.commit() == true) reload()
    }

    /**
     * Writes [settings]. If the stored rules did not all load (damaged, or written by a newer
     * version), their original text is first kept under its own key: the screens only ever saw
     * the readable part, and saving that alone would erase the rest for good.
     */
    // The KTX helper discards the commit result needed to show a save failure.
    @SuppressLint("UseKtx", "ApplySharedPref")
    fun save(settings: RuleSettings): Boolean = synchronized(RuleStore.LOCK) { saveLocked(settings) }

    fun saveRules(rules: List<Rule>): RuleSettings? = synchronized(RuleStore.LOCK) {
        val settings = RuleSettings(rules, readLocked().enabled && rules.isNotEmpty())
        settings.takeIf(::saveLocked)
    }

    fun setEnabled(enabled: Boolean): RuleSettings? = updateEnabled { enabled }

    @SuppressLint("UseKtx", "ApplySharedPref")
    internal fun updateEnabled(change: (Boolean) -> Boolean): RuleSettings? = synchronized(RuleStore.LOCK) {
        val current = readLocked()
        val enabled = change(current.enabled) && current.rules.isNotEmpty()
        val saved = preferences.edit().putBoolean(RuleStore.KEY_ENABLED, enabled).commit()
        if (readLocked().enabled != current.enabled) RuleStore.revision.value++
        current.copy(enabled = enabled).takeIf { saved }
    }

    // commit() on purpose: the caller needs to know whether the write landed, which the KTX edit hides.
    @SuppressLint("UseKtx")
    private fun saveLocked(settings: RuleSettings): Boolean {
        val previous = readLocked()
        val editor = preferences.edit()
        RuleStore.toKeep(cachedSource, cached, alreadyKept = preferences.contains(RuleStore.KEY_KEPT))?.let { editor.putString(RuleStore.KEY_KEPT, it) }
        val saved = (putRules(editor, settings.rules) ?: return false)
            .putBoolean(RuleStore.KEY_ENABLED, settings.enabled)
            .remove(RuleStore.LEGACY_RULES)
            .commit()
        // A failed disk commit can still change the in-memory preferences used by the listener.
        if (readLocked() != previous) RuleStore.revision.value++
        return saved
    }

    companion object {
        /** One lock for every RuleStore, because each screen and receiver makes its own. */
        internal val LOCK = Any()
        internal val revision = MutableStateFlow(0L)
        internal val changes = revision.asStateFlow()

        /**
         * The stored text to set aside before a save replaces it: only when part of it never
         * loaded, and never over an earlier copy, which holds the oldest rules not yet recovered.
         */
        internal fun toKeep(stored: String?, decoded: RuleJson.Decoded, alreadyKept: Boolean): String? =
            stored?.takeIf { decoded.lost && !alreadyKept }

        internal const val KEY_RULES = "rules_v2"
        internal const val KEY_ENABLED = "enabled"
        internal const val LEGACY_RULES = "rules"
        internal const val KEY_KEPT = "rules_unreadable"
        internal const val KEY_WHO_REVIEWED = "who_list_decides_reviewed"
        internal const val KEY_HEADERS = "web_headers_sealed"
    }
}
