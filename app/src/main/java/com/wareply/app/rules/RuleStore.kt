// Keeps the rules and the automation switch in private app storage.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

data class RuleSettings(val rules: List<Rule> = emptyList(), val enabled: Boolean = false)

class RuleStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_rule", Context.MODE_PRIVATE)
    private var cachedSource: String? = null
    private var cachedRules = emptyList<Rule>()

    @Synchronized
    fun read(): RuleSettings {
        val source = preferences.getString(KEY_RULES, null)
        if (source != cachedSource) {
            cachedRules = source?.let(::decode).orEmpty()
            cachedSource = source
        }
        return RuleSettings(cachedRules, preferences.getBoolean(KEY_ENABLED, false) && cachedRules.isNotEmpty())
    }

    // The KTX helper discards the commit result needed to show a save failure.
    @SuppressLint("UseKtx", "ApplySharedPref")
    fun save(settings: RuleSettings): Boolean =
        preferences
            .edit()
            .putString(KEY_RULES, encode(settings.rules))
            .putBoolean(KEY_ENABLED, settings.enabled)
            .remove(LEGACY_RULES)
            .commit()

    companion object {
        private const val KEY_RULES = "rules_v2"
        private const val KEY_ENABLED = "enabled"
        private const val LEGACY_RULES = "rules"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

        fun encode(rules: List<Rule>): String = json.encodeToString(rules.map(::sanitize))

        /** Stored data is still treated as untrusted: anything malformed is dropped or clamped. */
        fun decode(encoded: String): List<Rule> {
            if (!boundedRuleJson(encoded, MAX_STORED_CHARS)) return emptyList()
            return try {
                RuleTree.connected(
                    json.decodeFromString<List<Rule>>(encoded)
                        .take(Rule.MAX_RULES)
                        .filter(::validIdentity)
                        .distinctBy { it.id }
                        .map(::sanitize)
                )
            } catch (_: SerializationException) {
                emptyList()
            } catch (_: IllegalArgumentException) {
                emptyList()
            }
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
