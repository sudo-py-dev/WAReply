// Keeps the rules and the automation switch in private app storage.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

data class RuleSettings(val rules: List<Rule> = emptyList(), val enabled: Boolean = false)

class RuleStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("reply_rule", Context.MODE_PRIVATE))

    private var cachedSource: String? = null
    private var cached = Decoded(emptyList(), lost = false)

    fun read(): RuleSettings = synchronized(LOCK) { readLocked() }

    private fun readLocked(): RuleSettings {
        val source = preferences.getString(KEY_RULES, null)
        if (source != cachedSource) {
            cached = source?.let(::decodeStored) ?: Decoded(emptyList(), lost = false)
            cachedSource = source
        }
        if (!preferences.getBoolean(KEY_WHO_REVIEWED, false)) reviewWhoOnce()
        return RuleSettings(cached.rules, preferences.getBoolean(KEY_ENABLED, false) && cached.rules.isNotEmpty())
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
            preferences.edit().putBoolean(KEY_WHO_REVIEWED, true).commit()
            return
        }
        if (cached.lost) return
        val encoded = encode(marked)
        if (preferences.edit().putString(KEY_RULES, encoded).putBoolean(KEY_WHO_REVIEWED, true).commit()) {
            cached = Decoded(marked, lost = false)
            cachedSource = encoded
        }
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
        private const val KEY_WHO_REVIEWED = "who_list_decides_reviewed"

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
            val rules = linked(
                RuleTree.connected(
                    read.take(Rule.MAX_RULES).filter(::validIdentity).distinctBy { it.id }.map(::sanitize),
                ),
            )
            return Decoded(rules, lost = rules.size < items.size)
        }

        internal fun validIdentity(rule: Rule): Boolean =
            validId(rule.id) && (rule.parentId?.let(::validId) ?: true)

        private fun validId(id: String): Boolean =
            id.length in 1..Rule.MAX_NAME_ENTRY && id.isNotBlank() && id.none(Char::isISOControl)

        /**
         * Pulls every field of a rule that came from storage or a backup back into range: texts lose
         * control characters and unpaired surrogates and are cut to their limits, numbers are clamped,
         * and a pause cannot reach further than a month ahead of [now].
         */
        fun sanitize(rule: Rule, now: Long = System.currentTimeMillis()): Rule =
            rule.copy(
                name = text(rule.name, Rule.MAX_NAME),
                trigger = text(rule.trigger, Rule.MAX_TRIGGER, keepBreaks = true),
                similarity = rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY),
                replies = rule.replies.take(Rule.MAX_REPLIES).map { text(it, Rule.MAX_REPLY, keepBreaks = true) }.ifEmpty { listOf("") },
                only = names(rule.only),
                ignore = names(rule.ignore),
                snoozedUntil = rule.snoozedUntil.coerceIn(0L, now.coerceAtLeast(0L) + Rule.MAX_SNOOZE_MS),
                delayMin = rule.delayMin.coerceIn(0, Rule.MAX_DELAY),
                delayMax = rule.delayMax.coerceIn(rule.delayMin.coerceIn(0, Rule.MAX_DELAY), Rule.MAX_DELAY),
                pauseMinutes = rule.pauseMinutes.coerceIn(0, Rule.MAX_PAUSE),
                followUpMinutes = rule.followUpMinutes.coerceIn(1, Rule.MAX_PAUSE),
                webUrl = text(rule.webUrl.trim(), com.wareply.app.web.WebReply.MAX_URL),
                webHeaders = text(rule.webHeaders, com.wareply.app.web.WebReply.MAX_HEADERS_TEXT, keepBreaks = true),
                sheetUrl = text(rule.sheetUrl.trim(), com.wareply.app.web.WebReply.MAX_URL),
                aiPrompt = text(rule.aiPrompt.trim(), com.wareply.app.web.AiReply.MAX_PROMPT, keepBreaks = true),
                parentId = rule.parentId?.takeIf { it != rule.id },
                schedule = rule.schedule?.let(::window),
                moreTimes = rule.moreTimes.take(Rule.MAX_TIMES - 1).map(::window),
                pauseUntil = rule.pauseUntil.takeIf { it in 0 until MINUTES_PER_DAY } ?: -1,
                chance = rule.chance.coerceIn(Rule.MIN_CHANCE, Rule.MAX_CHANCE),
                label = text(rule.label.trim(), Rule.MAX_LABEL),
                apps = rule.apps.filter { it in Rule.APP_KINDS }.toSet(),
                goTo = rule.goTo?.takeIf { it != rule.id && validId(it) },
            )

        private fun window(schedule: Schedule): Schedule = schedule.copy(
            days = schedule.days.filter { day -> day in 1..7 }.toSet(),
            start = schedule.start.coerceIn(0, MINUTES_PER_DAY - 1),
            end = schedule.end.coerceIn(0, MINUTES_PER_DAY - 1),
        )

        /** Drops links to rules that are not in [rules], so a "go to" never points at nothing. */
        internal fun linked(rules: List<Rule>): List<Rule> {
            val ids = rules.mapTo(HashSet()) { it.id }
            return rules.map { rule -> if (rule.goTo != null && rule.goTo !in ids) rule.copy(goTo = null) else rule }
        }

        private fun names(entries: List<String>): List<String> =
            entries.take(Rule.MAX_NAMES).map { text(it, Rule.MAX_NAME_ENTRY) }

        /**
         * [value] without control characters (line breaks stay when [keepBreaks]) and without
         * unpaired surrogates, cut to [max] without splitting an emoji.
         */
        internal fun text(value: String, max: Int, keepBreaks: Boolean = false): String {
            val out = StringBuilder(minOf(value.length, max))
            var i = 0
            while (i < value.length && out.length < max) {
                val c = value[i]
                when {
                    c.isHighSurrogate() && i + 1 < value.length && value[i + 1].isLowSurrogate() -> {
                        if (out.length + 2 <= max) out.append(c).append(value[i + 1]) else break
                        i++
                    }

                    c.isSurrogate() -> Unit

                    c.isISOControl() && !(keepBreaks && (c == '\n' || c == '\r' || c == '\t')) -> Unit

                    else -> out.append(c)
                }
                i++
            }
            return out.toString()
        }

        private const val MINUTES_PER_DAY = 24 * 60

        // JSON can expand each UTF-16 code unit to a six-character escape.
        private const val MAX_STORED_CHARS = Rule.MAX_RULES * (
            Rule.MAX_REPLIES * Rule.MAX_REPLY +
                2 * Rule.MAX_NAMES * Rule.MAX_NAME_ENTRY + Rule.MAX_TRIGGER + Rule.MAX_NAME + 1024
            ) * 6
    }
}
