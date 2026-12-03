// Evaluates bounded message text with RE2/J's linear-time regex engine.
package com.wareply.app

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException

internal enum class MatchResult { MATCH, NO_MATCH, INVALID }

internal enum class Audience { DIRECT, NUMBER, GROUP }

internal data class SavedRule(
    val pattern: String,
    val reply: String,
    val audience: Audience = Audience.DIRECT,
    val target: String = "",
)

internal data class Conversation(val group: Boolean, val title: String?, val number: String?)

internal object ReplyRule {
    const val MAX_PATTERN = 256
    const val MAX_MESSAGE = 2048
    const val MAX_REPLY = 1000
    const val MAX_TARGET = 128
    const val MAX_RULES = 50

    fun phoneNumber(value: String): String? {
        if (value.length > MAX_TARGET) return null
        val compact = value.filterNot { it in " -.()" }
        if (!compact.startsWith('+') || compact.length !in 3..16) return null
        val digits = compact.drop(1).map { it.digitToIntOrNull() ?: return null }
        if (digits.first() == 0) return null
        return digits.joinToString(separator = "", prefix = "+")
    }

    fun select(rules: List<SavedRule>, chat: Conversation, body: String): SavedRule? {
        fun SavedRule.matches() =
            validReply(reply) && evaluate(pattern, body) == MatchResult.MATCH

        if (chat.group) {
            return rules.firstOrNull {
                it.audience == Audience.GROUP && it.target.isNotBlank() &&
                    it.target == chat.title && it.matches()
            }
        }
        val numberRule = chat.number?.let { number ->
            rules.firstOrNull {
                it.audience == Audience.NUMBER && it.target == number && it.matches()
            }
        }
        return numberRule ?: rules.firstOrNull { it.audience == Audience.DIRECT && it.matches() }
    }

    fun evaluate(pattern: String, message: String): MatchResult {
        if (pattern.isBlank() || pattern.length > MAX_PATTERN) return MatchResult.INVALID
        return try {
            val regex = Pattern.compile(pattern)
            if (message.length <= MAX_MESSAGE && regex.matcher(message).find()) {
                MatchResult.MATCH
            } else {
                MatchResult.NO_MATCH
            }
        } catch (_: PatternSyntaxException) {
            MatchResult.INVALID
        }
    }

    fun validReply(reply: String) = reply.isNotBlank() && reply.length <= MAX_REPLY
}
