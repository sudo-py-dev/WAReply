// Builds the request that asks an AI for rules.
package com.wareply.app.web

import com.wareply.app.web.DraftPromptText.asPromptParagraph
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

internal object DraftPrompt {
    /** Rules JSON needs more room than a chat reply, and reasoning models spend part of it thinking. */
    private const val MAX_TOKENS = 8000

    /** One failed answer is sent back for a single fix; the answer text itself is capped. */
    private const val MAX_BAD_ANSWER = 8 * 1024

    private val TAG = Regex("</?\\s*description\\s*>", RegexOption.IGNORE_CASE)

    /** The part of the instructions that depends on the user's choices. */
    internal fun styleText(style: AiDraft.Style): String {
        val tag = style.languageTag
        val language = if (tag == null) {
            DraftPromptText.SAME_LANGUAGE
        } else {
            val name = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.ENGLISH)
            """
                Write every name, label and reply in $name, whatever language the description is in,
                as a native speaker would write it: short, natural sentences, never a word-for-word translation.
                Write keywords in the language customers will write in: $name, plus the description's language when it differs.
            """.asPromptParagraph()
        }
        return "$language ${style.tone.prompt}"
    }

    /** The description as sent: trimmed, capped, control characters and fence tags removed. */
    internal fun cleanDescription(description: String): String =
        TAG.replace(description, " ")
            .filter { it == '\n' || !it.isISOControl() }
            .trim()
            .take(AiDraft.MAX_DESCRIPTION)

    fun requestBody(
        model: String,
        description: String,
        endpoint: String = AiReply.DEFAULT_ENDPOINT,
        retry: AiDraft.Retry? = null,
        style: AiDraft.Style = AiDraft.Style(),
        history: List<AiDraft.Exchange> = emptyList(),
    ): String {
        val clarification =
            if (history.size < AiDraft.MAX_QUESTIONS) DraftPromptText.ASK_FOR_DETAILS else DraftPromptText.DRAFT_WITH_AVAILABLE_DETAILS
        val system = listOf(
            DraftPromptText.INTRO,
            DraftPromptText.GUARD,
            clarification,
            DraftPromptText.SPEC,
            DraftPromptText.FACTS,
            DraftPromptText.MATCHING,
            DraftPromptText.MENUS,
            DraftPromptText.EXAMPLE,
            styleText(style),
            DraftPromptText.CHECK,
        )
            .joinToString(separator = " ", postfix = " ")
        val ask = DraftPromptText.OPEN + cleanDescription(description) + DraftPromptText.CLOSE
        val anthropic = AiProvider.protocolOf(endpoint) == AiProtocol.ANTHROPIC
        val messages = buildJsonArray {
            if (!anthropic) add(buildJsonObject { put("role", "system"); put("content", system) })
            history.take(AiDraft.MAX_QUESTIONS).forEach { exchange ->
                add(buildJsonObject { put("role", "user"); put("content", DraftPromptText.OPEN + cleanDescription(exchange.message) + DraftPromptText.CLOSE) })
                add(
                    buildJsonObject {
                        put("role", "assistant")
                        put("content", buildJsonObject { put("question", exchange.question.take(DraftAnswer.MAX_QUESTION_LENGTH)) }.toString())
                    },
                )
            }
            add(buildJsonObject { put("role", "user"); put("content", ask) })
            if (retry != null) {
                // Providers refuse an empty assistant turn, so an empty answer is asked for again without it.
                if (retry.answer.isNotBlank()) {
                    add(buildJsonObject { put("role", "assistant"); put("content", retry.answer.take(MAX_BAD_ANSWER)) })
                }
                add(buildJsonObject { put("role", "user"); put("content", retry.feedback) })
            }
        }
        val body = buildJsonObject {
            put("model", model.trim())
            val groq = !anthropic && AiProvider.detect(endpoint) == AiProvider.GROQ
            val completionTokens = !anthropic && (groq || AiProvider.usesCompletionTokens(endpoint))
            put(if (completionTokens) "max_completion_tokens" else "max_tokens", MAX_TOKENS)
            if (groq) put("response_format", buildJsonObject { put("type", "json_object") })
            if (anthropic) put("system", system)
            put("messages", messages)
        }
        return body.toString()
    }
}
