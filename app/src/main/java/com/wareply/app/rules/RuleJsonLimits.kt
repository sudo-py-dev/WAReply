// Bounds structural work before deserializing rules or untrusted backups.
package com.wareply.app.rules

internal fun boundedRuleJson(text: String, maxChars: Int): Boolean =
    boundedJson(text, maxChars, MAX_RULE_JSON_DEPTH, MAX_RULE_JSON_SEPARATORS)

/**
 * True when [text] is balanced JSON within [maxChars], nested at most [maxDepth] deep and with at
 * most [maxSeparators] commas. Run it before decoding anything that came from outside the code
 * path that wrote it, so a hostile or damaged value cannot cost much time, stack or memory.
 */
internal fun boundedJson(text: String, maxChars: Int, maxDepth: Int, maxSeparators: Int): Boolean {
    if (text.length > maxChars) return false
    var depth = 0
    var separators = 0
    var quoted = false
    var escaped = false
    for (char in text) {
        if (quoted) {
            when {
                escaped -> escaped = false
                char == '\\' -> escaped = true
                char == '"' -> quoted = false
            }
        } else {
            when (char) {
                '"' -> quoted = true
                '{', '[' -> if (++depth > maxDepth) return false
                '}', ']' -> if (--depth < 0) return false
                ',' -> if (++separators > maxSeparators) return false
            }
        }
    }
    return depth == 0 && !quoted
}

private const val MAX_RULE_JSON_DEPTH = 16

// Two contact lists per rule, plus room for fields, replies, and schedule days.
private const val MAX_RULE_JSON_SEPARATORS = Rule.MAX_RULES * (2 * Rule.MAX_NAMES + 64)
