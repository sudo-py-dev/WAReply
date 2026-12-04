// Keeps the rules and the automation switch in private app storage.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

data class RuleSettings(val rules: List<Rule> = emptyList(), val enabled: Boolean = false)

class RuleStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_rule", Context.MODE_PRIVATE)
    private var cachedSource: String? = null
    private var cached = Decoded(emptyList(), lost = false)

    fun read(): RuleSettings = synchronized(LOCK) { readLocked() }

    private fun readLocked(): RuleSettings {
        val source = preferences.getString(KEY_RULES, null)
        if (source != cachedSource) {
            cached = source?.let(::decodeStored) ?: Decoded(emptyList(), lost = false)
            cachedSource = source
        }
        return RuleSettings(cached.rules, preferences.getBoolean(KEY_ENABLED, false) && cached.rules.isNotEmpty())
    }

    /**
     * Writes [settings]. If the stored rules did not all load (damaged, or written by a newer
     * version), their original text is first kept under its own key: the screens only ever saw
     * the readable part, and saving that alone would erase the rest for good.
     */
    // The KTX helper discards the commit result needed to show a save failure.
    @SuppressLint("UseKtx", "ApplySharedPref")
    fun save(settings: RuleSettings): Boolean = synchronized(LOCK) { saveLocked(settings) }

    fun saveRules(rules: List<Rule>): RuleSettings? = synchronized(LOCK) {
        val settings = RuleSettings(rules, readLocked().enabled && rules.isNotEmpty())
        settings.takeIf(::saveLocked)
    }

    fun setEnabled(enabled: Boolean): RuleSettings? = synchronized(LOCK) {
        val current = readLocked()
        current.copy(enabled = enabled && current.rules.isNotEmpty()).takeIf(::saveLocked)
    }

    /**
     * Reads the settings, changes them and writes them back as one step, so another writer in the
     * app (the screens, an automation command) cannot slip in between and be overwritten.
     */
    fun update(change: (RuleSettings) -> RuleSettings): Boolean = synchronized(LOCK) { saveLocked(change(readLocked())) }

    // commit() on purpose: the caller needs to know whether the write landed, which the KTX edit hides.
    @SuppressLint("UseKtx")
    private fun saveLocked(settings: RuleSettings): Boolean {
        readLocked()
        val editor = preferences.edit()
        toKeep(cachedSource, cached, alreadyKept = preferences.contains(KEY_KEPT))?.let { editor.putString(KEY_KEPT, it) }
        return editor
            .putString(KEY_RULES, encode(settings.rules))
            .putBoolean(KEY_ENABLED, settings.enabled)
            .remove(LEGACY_RULES)
            .commit()
    }

    /** The rules that loaded, and whether anything stored was left out. */
    internal data class Decoded(val rules: List<Rule>, val lost: Boolean)

    companion object {
        /** One lock for every RuleStore, because each screen and receiver makes its own. */
        private val LOCK = Any()

        /**
         * The stored text to set aside before a save replaces it: only when part of it never
         * loaded, and never over an earlier copy, which holds the oldest rules not yet recovered.
         */
        internal fun toKeep(stored: String?, decoded: Decoded, alreadyKept: Boolean): String? =
            stored?.takeIf { decoded.lost && !alreadyKept }

        private const val KEY_RULES = "rules_v2"
        private const val KEY_ENABLED = "enabled"
        private const val LEGACY_RULES = "rules"
        private const val KEY_KEPT = "rules_unreadable"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

        fun encode(rules: List<Rule>): String = json.encodeToString(rules.map(::sanitize))

        /** Stored data is still treated as untrusted: anything malformed is dropped or clamped. */
        fun decode(encoded: String): List<Rule> = decodeStored(encoded).rules

        /**
         * Reads each rule on its own, so one damaged rule, or a value only a newer version knows,
         * costs that rule and not the whole list. Such a rule is left out, never guessed at: a
         * rule read with a different match type could answer people it was never meant for.
         */
        internal fun decodeStored(encoded: String): Decoded {
            if (encoded.isBlank()) return Decoded(emptyList(), lost = false)
            if (!boundedRuleJson(encoded, MAX_STORED_CHARS)) return Decoded(emptyList(), lost = true)
            val items = try {
                json.parseToJsonElement(encoded) as? JsonArray
            } catch (_: SerializationException) {
                null
            } ?: return Decoded(emptyList(), lost = true)
            val read = items.mapNotNull { item ->
                try {
                    json.decodeFromJsonElement(Rule.serializer(), item)
                } catch (_: SerializationException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            val rules = RuleTree.connected(
                read.take(Rule.MAX_RULES).filter(::validIdentity).distinctBy { it.id }.map(::sanitize)
            )
            return Decoded(rules, lost = rules.size < items.size)
        }

        internal fun validIdentity(rule: Rule): Boolean =
            validId(rule.id) && (rule.parentId?.let(::validId) ?: true)

        private fun validId(id: String): Boolean =
            id.length in 1..Rule.MAX_NAME_ENTRY && id.isNotBlank() && id.none(Char::isISOControl)

        fun sanitize(rule: Rule): Rule =
            rule.copy(
                name = rule.name.take(Rule.MAX_NAME),
                trigger = rule.trigger.take(Rule.MAX_TRIGGER),
                similarity = rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY),
                replies = rule.replies.take(Rule.MAX_REPLIES).map { it.take(Rule.MAX_REPLY) }.ifEmpty { listOf("") },
                only = rule.only.take(Rule.MAX_NAMES).map { it.take(Rule.MAX_NAME_ENTRY) },
                ignore = rule.ignore.take(Rule.MAX_NAMES).map { it.take(Rule.MAX_NAME_ENTRY) },
                snoozedUntil = rule.snoozedUntil.coerceAtLeast(0L),
                delayMin = rule.delayMin.coerceIn(0, Rule.MAX_DELAY),
                delayMax = rule.delayMax.coerceIn(rule.delayMin.coerceIn(0, Rule.MAX_DELAY), Rule.MAX_DELAY),
                pauseMinutes = rule.pauseMinutes.coerceIn(0, Rule.MAX_PAUSE),
                followUpMinutes = rule.followUpMinutes.coerceIn(1, Rule.MAX_PAUSE),
                webUrl = rule.webUrl.trim().take(com.wareply.app.web.WebReply.MAX_URL),
                webHeaders = rule.webHeaders.take(com.wareply.app.web.WebReply.MAX_HEADERS_TEXT),
                sheetUrl = rule.sheetUrl.trim().take(com.wareply.app.web.WebReply.MAX_URL),
                aiPrompt = rule.aiPrompt.trim().take(com.wareply.app.web.AiReply.MAX_PROMPT),
                parentId = rule.parentId?.takeIf { it != rule.id },
                schedule = rule.schedule?.let {
                    it.copy(
                        days = it.days.filter { day -> day in 1..7 }.toSet(),
                        start = it.start.coerceIn(0, MINUTES_PER_DAY - 1),
                        end = it.end.coerceIn(0, MINUTES_PER_DAY - 1),
                    )
                },
            )

        private const val MINUTES_PER_DAY = 24 * 60
        // JSON can expand each UTF-16 code unit to a six-character escape.
        private const val MAX_STORED_CHARS = Rule.MAX_RULES * (Rule.MAX_REPLIES * Rule.MAX_REPLY +
            2 * Rule.MAX_NAMES * Rule.MAX_NAME_ENTRY + Rule.MAX_TRIGGER + Rule.MAX_NAME + 1024) * 6
    }
}
