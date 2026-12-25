// Checks the rules an AI wrote: right language, no made-up details, and menus that answer every option.
package com.wareply.app.web

import com.wareply.app.rules.MatchResult
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.TextMatcher
import com.wareply.app.rules.TriggerKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

internal object DraftChecks {
    /** The script a language is written in, where one script is enough to tell it apart; checked after the answer. */
    private val SCRIPTS = mapOf(
        "he" to Character.UnicodeScript.HEBREW,
        "ar" to Character.UnicodeScript.ARABIC,
        "fa" to Character.UnicodeScript.ARABIC,
        "ru" to Character.UnicodeScript.CYRILLIC,
        "uk" to Character.UnicodeScript.CYRILLIC,
        "hi" to Character.UnicodeScript.DEVANAGARI,
        "ko" to Character.UnicodeScript.HANGUL,
        "zh" to Character.UnicodeScript.HAN,
    ) + listOf("en", "es", "fr", "de", "pt", "it", "tr", "pl", "nl", "id").associateWith { Character.UnicodeScript.LATIN }

    private val PLACEHOLDER = Regex("\\{[a-z_0-9]+\\}")

    /** The script most letters of [text] are in, placeholders left out; null when it has no letters. */
    internal fun dominantScript(text: String): Character.UnicodeScript? {
        val counts = HashMap<Character.UnicodeScript, Int>()
        PLACEHOLDER.replace(text, " ").codePoints().forEach { point ->
            if (Character.isLetter(point)) {
                val script = Character.UnicodeScript.of(point)
                if (script != Character.UnicodeScript.COMMON && script != Character.UnicodeScript.INHERITED) {
                    counts[script] = (counts[script] ?: 0) + 1
                }
            }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    /**
     * Feedback when the user picked a reply language and the names and replies are written in
     * another script, or null when they fit or cannot be told apart by script.
     */
    internal fun languageFeedback(rules: List<Rule>, style: AiDraft.Style): String? {
        val tag = style.languageTag ?: return null
        val expected = SCRIPTS[tag] ?: return null
        val text = rules.joinToString(" ") { rule -> rule.name + " " + rule.replies.joinToString(" ") }
        val found = dominantScript(text) ?: return null
        if (found == expected) return null
        val name = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.ENGLISH)
        return "The names and replies must be written in $name. Answer again with the same rules, translated, as the JSON only."
    }

    private val LINK = Regex("(?i)\\b(?:https?://|www\\.)\\S+")
    private val EMAIL = Regex("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+")
    private val PHONE = Regex("\\+?\\p{Nd}[\\p{Nd} ().-]{7,}\\p{Nd}")
    private const val AMOUNT = """\p{Nd}{1,15}(?:[.,\p{Zs}]\p{Nd}{1,3}){0,5}(?![.,]?\p{Nd})"""
    private val EXACT_DETAIL = Regex(
        """(?i)(?<!\p{Nd})(?:[01]?[0-9]|2[0-3]):[0-5][0-9](?!\p{Nd})|""" +
            """\p{Sc}\h*$AMOUNT|(?<!\p{Nd})$AMOUNT\h*(?:USD|EUR|GBP|ILS|NIS|SAR|AED|\p{Sc})(?!\p{L})""",
    )

    /** Fewer digits than this is a date, a price or an order number, not a phone number. */
    private const val PHONE_DIGITS = 9

    /** A numbered menu line, "1. Hours" or "2) Prices"; a time such as 09:00 is not one. */
    private val OPTION = Regex("^\\s*(?:[-*•]\\s+)?(\\p{Nd}{1,2})\\s*[.):-]\\s+[^\\s\\p{Nd}]")

    /** The most items named in one piece of feedback, so a bad answer cannot grow the retry. */
    private const val MAX_FEEDBACK_ITEMS = 10

    /** Detects unsupported contact details, clock times and currency amounts in replies. */
    internal fun inventedDetails(rules: List<Rule>, description: String): List<String> {
        fun contacts(text: String) = (LINK.findAll(text) + EMAIL.findAll(text))
            .map { it.value.trimEnd('.', ',', ')', '!', '?', ';', ':') }
        fun digits(number: String) = number.filter(Char::isDigit).map { it.digitToInt() }.joinToString("")
        val knownContacts = contacts(description).toSet()
        val knownNumbers = PHONE.findAll(description).map { digits(it.value) }.toSet()
        val knownDetails = EXACT_DETAIL.findAll(description).map { it.value.lowercase(Locale.ROOT) }.toSet()
        val replies = rules.flatMap { it.replies }.joinToString("\n")
        val links = contacts(replies).filter { it !in knownContacts }
        val phones = PHONE.findAll(replies).map { it.value.trim() }.filter { number ->
            val numberDigits = digits(number)
            numberDigits.length >= PHONE_DIGITS && numberDigits !in knownNumbers
        }
        val details = EXACT_DETAIL.findAll(replies).map { it.value }.filter { it.lowercase(Locale.ROOT) !in knownDetails }
        return (links + phones + details).distinct().take(MAX_FEEDBACK_ITEMS).toList()
    }

    /** Numbered menu choices that do not have exactly one exact, numeric-only follow-up to answer them. */
    internal fun badMenuOptions(rules: List<Rule>): List<String> = rules.asSequence().flatMap { rule ->
        // Links have already been checked. Just like at runtime, goTo can hand off to another menu's children.
        val children = rules.filter { it.parentId == (rule.goTo ?: rule.id) }
        val replies = if (rule.replyMode == ReplyMode.ALL) listOf(rule.replies.joinToString("\n")) else rule.replies
        replies.asSequence().flatMap { reply ->
            val offered = reply.lineSequence().mapNotNull { OPTION.find(it)?.groupValues?.get(1) }.toList()
            if (offered.size < 2 && children.isEmpty()) {
                emptyList()
            } else {
                offered.filter { choice ->
                    val child = children.filter { TextMatcher.matchesText(it, choice) == MatchResult.MATCH }.singleOrNull()
                    offered.count { it == choice } != 1 || child == null || child.silent || child.kind != TriggerKind.TEXT ||
                        child.matchType != MatchType.EXACT || child.trigger.trim() != choice
                }.map { choice -> rule.name.ifBlank { rule.id } + ": option " + choice }
            }
        }
    }.distinct().take(MAX_FEEDBACK_ITEMS).toList()

    /** Feedback for structurally usable rules with detected unsupported details, or null. */
    internal fun contentFeedback(rules: List<Rule>, description: String): String? {
        val invented = inventedDetails(rules, description)
        if (invented.isEmpty()) return null
        return "Fix these problems and answer again with the JSON only. " +
            "These are not in the description, so replace each with a placeholder in square brackets: " +
            invented.joinToString(", ") + "."
    }

    private val DRAFT_PLACEHOLDER = Regex("""\[[^\[\]\r\n]+]""")

    internal fun hasUnfilledReply(rules: List<Rule>, userFacts: String): Boolean = rules.any { rule ->
        rule.replies.any { reply -> DRAFT_PLACEHOLDER.findAll(reply).any { it.value !in userFacts } }
    }

    /** Reviews can remove rules, so check links and numbered choices again on the final set before saving. */
    internal fun reviewIsValid(rules: List<Rule>): Boolean = structureFeedback(rules) == null && menuFeedback(rules) == null

    internal fun structureFeedback(rules: List<Rule>): String? {
        val ids = rules.mapTo(HashSet()) { it.id }
        if (ids.size != rules.size) {
            return "Every rule needs a unique id. Answer again with the complete JSON only."
        }
        val missing = rules.flatMap { listOfNotNull(it.parentId, it.goTo) }.filterNot { it in ids }.distinct().take(MAX_FEEDBACK_ITEMS)
        if (missing.isNotEmpty()) {
            return "These parentId or goTo values have no unique target: ${JsonArray(missing.map(::JsonPrimitive))}. " +
                "Use the exact id of the intended rule from the array. Answer with the complete JSON only."
        }
        val parents = rules.mapNotNullTo(HashSet()) { it.parentId }
        if (RuleTree.connected(rules).size != rules.size ||
            rules.any { it.goTo != null && (it.goTo == it.id || it.id in parents) }
        ) {
            return "Fix the follow-up links. Every parentId and goTo must point to another rule in the same array, " +
                "and every parent chain must reach a top-level rule within ${Rule.MAX_DEPTH} levels without a cycle. " +
                "A rule with its own children must omit goTo. " +
                "Answer with the complete JSON only."
        }
        return null
    }

    internal fun menuFeedback(rules: List<Rule>): String? {
        val bad = badMenuOptions(rules)
        if (bad.isEmpty()) return null
        return "Each numbered menu choice needs exactly one TEXT follow-up with matchType EXACT and the number alone as the trigger " +
            "(for example, \"trigger\":\"1\"). Fix these choices: ${bad.joinToString("; ")}. Answer with the complete JSON only."
    }
}
