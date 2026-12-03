// Bounds structural work before deserializing rules or untrusted backups.
package com.wareply.app.rules

internal fun boundedRuleJson(text: String, maxChars: Int): Boolean {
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
                '{', '[' -> if (++depth > MAX_RULE_JSON_DEPTH) return false
                '}', ']' -> if (--depth < 0) return false
                ',' -> if (++separators > MAX_RULE_JSON_SEPARATORS) return false
            }
        }
    }
    return depth == 0 && !quoted
}

private const val MAX_RULE_JSON_DEPTH = 16
// Two contact lists per rule, plus room for fields, replies, and schedule days.
private const val MAX_RULE_JSON_SEPARATORS = Rule.MAX_RULES * (2 * Rule.MAX_NAMES + 64)
