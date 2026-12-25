// What a rule row on Home says about its trigger and its extras, as plain data so it can be tested.
package com.wareply.app.ui.home

import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.Rule
import com.wareply.app.rules.TextMatcher
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.editor.ReplyKind
import com.wareply.app.ui.editor.replyKind

internal enum class TriggerChip { ANY, FIRST, KEYWORD, PATTERN }

/** The trigger chip of a rule: its kind, and for keywords the first keyword and how many more there are. */
internal data class TriggerInfo(val chip: TriggerChip, val keyword: String? = null, val more: Int = 0)

internal fun triggerInfo(rule: Rule): TriggerInfo = when {
    rule.kind == TriggerKind.ANY -> TriggerInfo(TriggerChip.ANY)

    rule.kind == TriggerKind.FIRST_MESSAGE -> TriggerInfo(TriggerChip.FIRST)

    rule.matchType == MatchType.REGEX -> TriggerInfo(TriggerChip.PATTERN)

    else -> {
        val words = TextMatcher.keywords(rule.trigger)
        TriggerInfo(TriggerChip.KEYWORD, words.firstOrNull().orEmpty(), (words.size - 1).coerceAtLeast(0))
    }
}

/** Small marks for what else shapes a rule, in a fixed order. */
internal enum class RuleBadge { SCHEDULE, CHATS, DELAY, ONLINE, SILENT }

internal fun badgesOf(rule: Rule): List<RuleBadge> = buildList {
    if (rule.schedule != null) add(RuleBadge.SCHEDULE)
    val filtered = rule.chats != ChatScope.DIRECT || rule.contacts != ContactFilter.EVERYONE || rule.only.isNotEmpty() || rule.ignore.isNotEmpty()
    if (filtered) add(RuleBadge.CHATS)
    if (rule.delayMax > 0) add(RuleBadge.DELAY)
    if (replyKind(rule).let { it != ReplyKind.TEXT && it != ReplyKind.SILENT }) add(RuleBadge.ONLINE)
    if (rule.silent) add(RuleBadge.SILENT)
}
