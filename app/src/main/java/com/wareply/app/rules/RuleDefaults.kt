// What a new rule starts with: who it answers, the delay, and whether it drops waiting replies.
// The defaults are held in a rule, so the same screens that edit a rule edit them.
package com.wareply.app.rules

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

object RuleDefaults {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    /** Keeps only the fields a default can set, so nothing else can ride along. */
    fun clean(value: Rule): Rule {
        val base = Rule(id = "defaults")
        return RuleCleaner.sanitize(
            base.copy(
                chats = value.chats,
                contacts = if (value.chats == ChatScope.GROUPS) ContactFilter.EVERYONE else value.contacts,
                only = value.only,
                ignore = value.ignore,
                delayMin = value.delayMin,
                delayMax = value.delayMax,
                cancelPending = value.cancelPending,
            ),
        )
    }

    fun encode(value: Rule): String = json.encodeToString(Rule.serializer(), clean(value))

    /** The saved defaults, or plain ones when nothing usable is stored. */
    fun decode(text: String?): Rule {
        if (text.isNullOrBlank() || !boundedRuleJson(text, MAX_JSON)) return clean(Rule(id = "defaults"))
        return try {
            clean(json.decodeFromString(Rule.serializer(), text))
        } catch (_: SerializationException) {
            clean(Rule(id = "defaults"))
        } catch (_: IllegalArgumentException) {
            clean(Rule(id = "defaults"))
        }
    }

    /** [rule] with the defaults filled in. Everything else about the rule stays as it was. */
    fun apply(rule: Rule, defaults: Rule): Rule {
        val d = clean(defaults)
        return rule.copy(
            chats = d.chats, contacts = d.contacts, only = d.only, ignore = d.ignore,
            delayMin = d.delayMin, delayMax = d.delayMax, cancelPending = d.cancelPending,
        )
    }

    private const val MAX_JSON = 64 * 1024
}
