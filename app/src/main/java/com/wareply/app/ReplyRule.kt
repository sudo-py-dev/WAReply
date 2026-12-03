// Evaluates bounded message text with RE2/J's linear-time regex engine.
package com.wareply.app

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException

internal enum class MatchResult { MATCH, NO_MATCH, INVALID }

internal object ReplyRule {
    const val MAX_PATTERN = 256
    const val MAX_MESSAGE = 2048
    const val MAX_REPLY = 1000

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
