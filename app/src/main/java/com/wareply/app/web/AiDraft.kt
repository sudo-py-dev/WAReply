// Create a rule from plain words: the user describes the replies they want, and their own AI
// provider turns the description into backup-file rules. The description is untrusted text and the
// answer is treated like a backup from a stranger: size-limited, parsed and cleaned by the same
// code that imports backup files, checked like any rule, stripped of online settings, and saved
// only after the user reviews it. Pure logic; the network call is passed in.
package com.wareply.app.web

import com.wareply.app.rules.Rule

object AiDraft {
    /** The longest description sent to the provider. */
    const val MAX_DESCRIPTION = 500

    internal const val MAX_QUESTIONS = 3

    /** One completed exchange. Only the user's words can supply facts for a draft. */
    data class Exchange(val message: String, val question: String)

    /** The first answer plus one fix. A second unusable answer ends the run. */
    const val ATTEMPTS = 2

    /** How the replies should sound. [AUTO] follows the description; the rest are chosen on the page. */
    enum class Tone(internal val prompt: String) {
        AUTO("Match the tone the description uses or asks for."),
        PROFESSIONAL("Make every reply professional and polite, like a business answering customers: full sentences, no slang, no emoji."),
        EVERYDAY("Make every reply sound like everyday texting between people who know each other: relaxed, natural, plain words."),
        FRIENDLY("Make every reply warm and friendly: kind, personal and welcoming, with one emoji at most."),
        BRIEF("Make every reply short and direct: one short sentence with only the facts."),
    }

    /**
     * Languages the user can ask the replies to be written in, as BCP 47 tags; null means the
     * description's own. A fixed list, so nothing the user types reaches the instructions.
     */
    val LANGUAGES = listOf("en", "he", "ar", "es", "fr", "de", "ru", "uk", "pt", "it", "tr", "pl", "nl", "fa", "hi", "id", "zh", "ja", "ko")

    /** The tone and language the user chose for the replies. */
    data class Style(val tone: Tone = Tone.AUTO, val language: String? = null) {
        /** A language outside [LANGUAGES] is ignored, so the instructions only ever hold known values. */
        internal val languageTag: String? get() = language?.takeIf { it in LANGUAGES }
    }

    /** One failed attempt, sent back so the model can fix it once. A blank [answer] is not echoed. */
    class Retry(val answer: String, val feedback: String)

    /** What an answer became: rules ready for review, or why not. [Failed.feedback] goes back to the model on a retry. */
    sealed interface Result {
        class Ready(val rules: List<Rule>) : Result
        class Failed(val reason: Reason, val feedback: String) : Result
    }

    enum class Reason { EMPTY, NOT_JSON, TRUNCATED, INVALID, TOO_MANY, PROBLEMS }

    /** Why a whole run failed, in terms the page can show. */
    enum class Failure { KEY, MODEL_OR_ADDRESS, LIMIT, SERVER, OFFLINE, READ, EMPTY, PROBLEMS, INCOMPLETE_MENU, TOO_MANY }

    /** How a whole run ended, retry included. */
    sealed interface Outcome {
        class Ready(val rules: List<Rule>) : Outcome
        class Question(val text: String) : Outcome
        class Failed(val failure: Failure) : Outcome
    }

    /** Drafting needs a usable key, an https address and a model; unlike a reply, it has no rule instructions to check. */
    fun ready(key: String, endpoint: String, model: String): Boolean =
        AiReply.validKey(key) && model.isNotBlank() && WebReply.validUrl(endpoint)

    /**
     * Blocking. Asks the provider through [send], and on an unusable answer sends the reason back
     * once for a fix; a second unusable answer ends the run. A server error repeats the request once,
     * unchanged: the model saw nothing it could fix. The other transport failures (key, limit, offline)
     * end it at once, because asking again would fail the same way. Structurally bad drafts
     * and drafts with detected invented details are never shown. A draft with only a language
     * concern can still be shown for review if the fix fails. Never throws.
     */
    internal fun generate(
        model: String,
        description: String,
        endpoint: String,
        existing: Int,
        style: Style = Style(),
        history: List<Exchange> = emptyList(),
        send: (String) -> WebClient.RawAnswer,
    ): Outcome = SafeWorker.guard<Outcome>(Outcome.Failed(Failure.OFFLINE)) {
        val prior = history.take(MAX_QUESTIONS)
        val userFacts = (prior.map { it.message } + description).joinToString("\n", transform = DraftPrompt::cleanDescription)
        var retry: Retry? = null
        var outcome: Outcome = Outcome.Failed(Failure.READ)
        var usable: List<Rule>? = null
        var checkingPlaceholders = false
        for (attempt in 1..ATTEMPTS) {
            val raw = send(DraftPrompt.requestBody(model, description, endpoint, retry, style, prior))
            val completion = raw.body?.let { AiReply.completion(it, endpoint) }
            val answer = completion?.text
            val problem = AiReply.problem(AiReply.Probe(raw.code, answer, raw.invalidKey))
            // A 200 with no readable text is a bad answer, not a broken connection: it gets the retry too.
            if (problem != null && problem != AiReply.Problem.ANSWER && problem != AiReply.Problem.SERVER) {
                return@guard usable?.let { Outcome.Ready(it) } ?: Outcome.Failed(problem.toFailure())
            }
            if (problem == AiReply.Problem.SERVER) {
                if (attempt == ATTEMPTS) return@guard usable?.let { Outcome.Ready(it) } ?: Outcome.Failed(Failure.SERVER)
                continue
            }
            val question = completion?.takeUnless { it.truncated }?.text?.let(DraftAnswer::readQuestion)
            if (question != null && (usable == null || checkingPlaceholders) &&
                prior.size < MAX_QUESTIONS && prior.none { it.question.equals(question, true) }
            ) {
                return@guard Outcome.Question(question)
            }
            val result = when {
                completion?.truncated == true -> Result.Failed(Reason.TRUNCATED, DraftAnswer.EMPTY_FEEDBACK)
                answer == null -> Result.Failed(Reason.EMPTY, DraftAnswer.EMPTY_FEEDBACK)
                question != null -> Result.Failed(Reason.INVALID, "Return the complete rules JSON now using the details provided.")
                else -> DraftAnswer.read(answer, existing)
            }
            when (result) {
                is Result.Ready -> {
                    val content = DraftChecks.contentFeedback(result.rules, userFacts)
                    val language = DraftChecks.languageFeedback(result.rules, style)
                    if (content == null) {
                        checkingPlaceholders = attempt < ATTEMPTS && prior.size < MAX_QUESTIONS && DraftChecks.hasUnfilledReply(result.rules, userFacts)
                        if (attempt == ATTEMPTS || (language == null && !checkingPlaceholders)) return@guard Outcome.Ready(result.rules)
                        usable = result.rules
                    } else {
                        outcome = Outcome.Failed(Failure.PROBLEMS)
                    }
                    val missingDetails = DraftPromptText.ASK_ABOUT_PLACEHOLDERS.takeIf { checkingPlaceholders }
                    retry = Retry(answer.orEmpty(), listOfNotNull(language, content, missingDetails).joinToString(" "))
                }

                is Result.Failed -> {
                    outcome = Outcome.Failed(result.reason.toFailure())
                    retry = Retry(answer.orEmpty(), result.feedback)
                }
            }
        }
        usable?.let { Outcome.Ready(it) } ?: outcome
    }

    private fun AiReply.Problem.toFailure(): Failure = when (this) {
        AiReply.Problem.KEY -> Failure.KEY
        AiReply.Problem.MODEL_OR_ADDRESS -> Failure.MODEL_OR_ADDRESS
        AiReply.Problem.LIMIT -> Failure.LIMIT
        AiReply.Problem.SERVER -> Failure.SERVER
        AiReply.Problem.OFFLINE -> Failure.OFFLINE
        AiReply.Problem.ANSWER -> Failure.READ
    }

    private fun Reason.toFailure(): Failure = when (this) {
        Reason.EMPTY -> Failure.EMPTY
        Reason.NOT_JSON, Reason.TRUNCATED, Reason.INVALID -> Failure.READ
        Reason.TOO_MANY -> Failure.TOO_MANY
        Reason.PROBLEMS -> Failure.PROBLEMS
    }
}
