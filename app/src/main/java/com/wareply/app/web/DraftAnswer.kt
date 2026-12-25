// Reads what an AI answered: rules, a question, or something unusable.
package com.wareply.app.web

import com.wareply.app.rules.Backup
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.web.AiDraft.Reason
import com.wareply.app.web.AiDraft.Result
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

internal object DraftAnswer {
    internal const val MAX_QUESTION_LENGTH = 240

    /** Where a backup object opens with its "app" key. */
    private val APP_KEY = Regex("\\{\\s*\"app\"\\s*:")

    internal val EMPTY_FEEDBACK = "The answer was empty or cut off. Answer again with only the JSON object, " +
        "using fewer rules and shorter replies if needed."
    private val NOT_JSON_FEEDBACK = "That was not usable. Answer with only the JSON object, no other text or Markdown."
    private val INVALID_FEEDBACK = "That JSON is not a WAReply version ${Backup.VERSION} backup. Answer with only " +
        "{\"app\":\"${Backup.APP}\",\"version\":${Backup.VERSION},\"rules\":[ ... ]} using the documented fields and enum values."

    internal fun readQuestion(answer: String): String? {
        val objectText = json(answer) ?: return null
        val payload = runCatching { Json.parseToJsonElement(objectText) }.getOrNull() as? JsonObject ?: return null
        if (payload.keys != setOf("question")) return null
        val question = (payload["question"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim() ?: return null
        return question.takeIf { it.length in 1..MAX_QUESTION_LENGTH && it.none(Char::isISOControl) }
    }

    /**
     * The rules a model answer describes, cleaned and checked exactly like a backup file, plus the
     * online-settings wipe and a forced off switch: a generated rule never replies before the user
     * turns it on. [existing] is the number of stored rules, so the rule budget holds.
     */
    fun read(answer: String, existing: Int): Result {
        if (answer.length > AiReply.MAX_RESPONSE_BYTES) return Result.Failed(Reason.INVALID, INVALID_FEEDBACK)
        val candidates = candidates(answer)
        if (candidates.isEmpty()) {
            return if (looksCutOff(answer)) Result.Failed(Reason.TRUNCATED, EMPTY_FEEDBACK) else Result.Failed(Reason.NOT_JSON, NOT_JSON_FEEDBACK)
        }
        val decoded = candidates.firstNotNullOfOrNull { Backup.readDraft(it) }
            ?: return if (looksCutOff(answer)) Result.Failed(Reason.TRUNCATED, EMPTY_FEEDBACK) else Result.Failed(Reason.INVALID, INVALID_FEEDBACK)
        val rules = resolveLinks(decoded)
        if (rules.isEmpty()) {
            return Result.Failed(Reason.EMPTY, "The rules array must hold at least one rule.")
        }
        val room = Rule.MAX_RULES - existing
        if (rules.size > room) {
            return Result.Failed(Reason.TOO_MANY, "Too many rules: use at most ${room.coerceAtLeast(1)}.")
        }
        DraftChecks.structureFeedback(rules)?.let { return Result.Failed(Reason.PROBLEMS, it) }
        val cleaned = rules.map(Backup::clean)
        val problems = cleaned.flatMap { rule ->
            RuleEngine.problems(rule).map { problem -> (rule.name.ifBlank { rule.id }) to problem }
        }
        if (problems.isNotEmpty()) {
            val feedback = problems.joinToString("; ", prefix = "Fix these problems and answer with the JSON only: ") { (name, problem) ->
                "$name: " + when (problem) {
                    RuleProblem.TRIGGER_REQUIRED -> "a TEXT rule needs at least one keyword or a pattern"

                    RuleProblem.TRIGGER_INVALID -> "the trigger is not a valid pattern or is longer than ${Rule.MAX_TRIGGER} characters"

                    RuleProblem.REPLY_REQUIRED ->
                        "write 1-${Rule.MAX_REPLIES} non-blank replies of at most ${Rule.MAX_REPLY} characters, unless the rule is silent"

                    RuleProblem.NAME_INVALID -> "an entry in only or ignore starts with + but is not a valid international number"

                    RuleProblem.DAYS_REQUIRED -> "every schedule needs at least one day"

                    RuleProblem.SHEET_INVALID -> "the sheet link is not a Google Sheets publish or export link"
                }
            }
            return Result.Failed(Reason.PROBLEMS, feedback)
        }
        DraftChecks.menuFeedback(cleaned)?.let { return Result.Failed(Reason.PROBLEMS, it) }
        return Result.Ready(cleaned.map { it.copy(enabled = false) })
    }

    /** Repair spelling differences only when a reference has exactly one possible target. */
    private fun resolveLinks(rules: List<Rule>): List<Rule> {
        val ids = rules.mapTo(HashSet()) { it.id }
        val bySpelling = ids.groupBy { it.trim().lowercase(Locale.ROOT) }
        fun resolve(id: String): String = if (id in ids) id else bySpelling[id.trim().lowercase(Locale.ROOT)]?.singleOrNull() ?: id
        return rules.map { it.copy(parentId = it.parentId?.let(::resolve), goTo = it.goTo?.let(::resolve)) }
    }

    /**
     * An answer that started the backup object but has more opening than closing braces stopped
     * mid-object: the model ran out of room. It gets the cut-off feedback, not the not-JSON one,
     * so the retry asks for fewer rules instead of repeating a mistake it did not make.
     */
    internal fun looksCutOff(answer: String): Boolean =
        APP_KEY.containsMatchIn(answer) && answer.count { it == '{' } > answer.count { it == '}' }

    /**
     * The JSON object in a model answer, or null when there is none. Fences and chat around the
     * object are dropped; anything malformed inside it is left for [Backup.readDraft] to refuse.
     */
    internal fun json(answer: String): String? = candidates(answer).firstOrNull()

    /**
     * Every place the backup object may start, best guess first: the answer itself, the inside of a
     * fence, the widest brace span, then each object that opens with the "app" key, so thinking
     * text or an example in front of the real answer does not hide it.
     */
    private fun candidates(answer: String): List<String> {
        if (answer.length > AiReply.MAX_RESPONSE_BYTES) return emptyList()
        var text = answer.trim()
        if (text.startsWith("```")) {
            text = text.substringAfter('\n', "").trim()
            if (text.endsWith("```")) text = text.dropLast(3).trim()
        }
        val end = text.lastIndexOf('}')
        if (end < 0) return emptyList()
        val starts = buildList {
            if (text.startsWith("{")) add(0)
            text.indexOf('{').takeIf { it >= 0 }?.let(::add)
            APP_KEY.findAll(text).take(Rule.MAX_RULES).forEach { add(it.range.first) }
        }
        return starts.distinct().filter { it < end }.map { text.substring(it, end + 1) }
    }

    /** The answer text of a provider reply, raw this time: the JSON must survive, not be cleaned like a chat reply. */
    fun parse(body: String, endpoint: String = AiReply.DEFAULT_ENDPOINT): String? = AiReply.completion(body, endpoint)?.text
}
