// Turns rules into the stored text and back. Damaged or newer rules are left out, never guessed at.
package com.wareply.app.rules

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

internal object RuleJson {
    /** The rules that loaded, and whether anything stored was left out. */
    internal data class Decoded(val rules: List<Rule>, val lost: Boolean)

    internal val HEADER_MAP = MapSerializer(String.serializer(), String.serializer())

    /** The web headers of [rules] by rule id, as they are sealed. Rules without headers are left out. */
    internal fun headersOf(rules: List<Rule>): Map<String, String> =
        rules.associate { it.id to RuleCleaner.text(it.webHeaders, Rule.MAX_WEB_HEADERS, keepBreaks = true) }
            .filterValues { it.isNotBlank() }

    /** [rules] with their opened headers back. A rule whose own text still holds headers (an older version's) keeps them. */
    internal fun withHeaders(rules: List<Rule>, headers: Map<String, String>): List<Rule> =
        rules.map { rule ->
            headers[rule.id]?.let { rule.copy(webHeaders = RuleCleaner.text(it, Rule.MAX_WEB_HEADERS, keepBreaks = true)) } ?: rule
        }

    internal fun decodeHeaders(opened: String): Map<String, String>? =
        try {
            json.decodeFromString(HEADER_MAP, opened)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun encode(rules: List<Rule>): String = json.encodeToString(rules.map(RuleCleaner::sanitize))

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
        val rules = RuleCleaner.linked(
            RuleTree.connected(
                read.take(Rule.MAX_RULES).filter(RuleCleaner::validIdentity).distinctBy { it.id }.map(RuleCleaner::sanitize),
            ),
        )
        return Decoded(rules, lost = rules.size < items.size)
    }

    // JSON can expand each UTF-16 code unit to a six-character escape.
    private const val MAX_STORED_CHARS = Rule.MAX_RULES * (
        Rule.MAX_REPLIES * Rule.MAX_REPLY +
            2 * Rule.MAX_NAMES * Rule.MAX_NAME_ENTRY + Rule.MAX_TRIGGER + Rule.MAX_NAME + 1024
        ) * 6
}
