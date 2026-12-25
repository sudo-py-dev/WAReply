// Pulls a rule from storage, a backup or an AI back into range.
package com.wareply.app.rules

internal object RuleCleaner {
    internal fun validIdentity(rule: Rule): Boolean =
        validId(rule.id) && (rule.parentId?.let(::validId) ?: true)

    private fun validId(id: String): Boolean =
        id.length in 1..Rule.MAX_NAME_ENTRY && id.isNotBlank() && id.none(Char::isISOControl)

    /**
     * Pulls every field of a rule that came from storage or a backup back into range: texts lose
     * control characters and unpaired surrogates and are cut to their limits, numbers are clamped,
     * and a pause cannot reach further than a month ahead of [now].
     */
    fun sanitize(rule: Rule, now: Long = System.currentTimeMillis()): Rule =
        rule.copy(
            name = text(rule.name, Rule.MAX_NAME),
            trigger = text(rule.trigger, Rule.MAX_TRIGGER, keepBreaks = true),
            similarity = rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY),
            replies = rule.replies.take(Rule.MAX_REPLIES).map { text(it, Rule.MAX_REPLY, keepBreaks = true) }.ifEmpty { listOf("") },
            only = names(rule.only),
            ignore = names(rule.ignore),
            snoozedUntil = rule.snoozedUntil.coerceIn(0L, now.coerceAtLeast(0L) + Rule.MAX_SNOOZE_MS),
            delayMin = rule.delayMin.coerceIn(0, Rule.MAX_DELAY),
            delayMax = rule.delayMax.coerceIn(rule.delayMin.coerceIn(0, Rule.MAX_DELAY), Rule.MAX_DELAY),
            pauseMinutes = rule.pauseMinutes.coerceIn(0, Rule.MAX_PAUSE),
            followUpMinutes = rule.followUpMinutes.coerceIn(1, Rule.MAX_PAUSE),
            webUrl = text(rule.webUrl.trim(), Rule.MAX_URL),
            webHeaders = text(rule.webHeaders, Rule.MAX_WEB_HEADERS, keepBreaks = true),
            sheetUrl = text(rule.sheetUrl.trim(), Rule.MAX_URL),
            aiPrompt = text(rule.aiPrompt.trim(), Rule.MAX_AI_PROMPT, keepBreaks = true),
            parentId = rule.parentId?.takeIf { it != rule.id },
            schedule = rule.schedule?.let(::window),
            moreTimes = rule.moreTimes.take(Rule.MAX_TIMES - 1).map(::window),
            pauseUntil = rule.pauseUntil.takeIf { it in 0 until MINUTES_PER_DAY } ?: -1,
            chance = rule.chance.coerceIn(Rule.MIN_CHANCE, Rule.MAX_CHANCE),
            label = text(rule.label.trim(), Rule.MAX_LABEL),
            apps = rule.apps.filter { it in Rule.APP_KINDS }.toSet(),
            goTo = rule.goTo?.takeIf { it != rule.id && validId(it) },
        )

    private fun window(schedule: Schedule): Schedule = schedule.copy(
        days = schedule.days.filter { day -> day in 1..7 }.toSet(),
        start = schedule.start.coerceIn(0, MINUTES_PER_DAY - 1),
        end = schedule.end.coerceIn(0, MINUTES_PER_DAY - 1),
    )

    /** Drops links to rules that are not in [rules], so a "go to" never points at nothing. */
    internal fun linked(rules: List<Rule>): List<Rule> {
        val ids = rules.mapTo(HashSet()) { it.id }
        return rules.map { rule -> if (rule.goTo != null && rule.goTo !in ids) rule.copy(goTo = null) else rule }
    }

    private fun names(entries: List<String>): List<String> =
        entries.take(Rule.MAX_NAMES).map { text(it, Rule.MAX_NAME_ENTRY) }

    /**
     * [value] without control characters (line breaks stay when [keepBreaks]) and without
     * unpaired surrogates, cut to [max] without splitting an emoji.
     */
    internal fun text(value: String, max: Int, keepBreaks: Boolean = false): String {
        val out = StringBuilder(minOf(value.length, max))
        var i = 0
        while (i < value.length && out.length < max) {
            val c = value[i]
            when {
                c.isHighSurrogate() && i + 1 < value.length && value[i + 1].isLowSurrogate() -> {
                    if (out.length + 2 <= max) out.append(c).append(value[i + 1]) else break
                    i++
                }

                c.isSurrogate() -> Unit

                c.isISOControl() && !(keepBreaks && (c == '\n' || c == '\r' || c == '\t')) -> Unit

                else -> out.append(c)
            }
            i++
        }
        return out.toString()
    }

    private const val MINUTES_PER_DAY = 24 * 60
}
