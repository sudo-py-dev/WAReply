// Short, localized descriptions of a rule's parts, shared by the list and the editor.
package com.wareply.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.wareply.app.R
import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.PhoneState
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSearch
import com.wareply.app.rules.Schedule
import com.wareply.app.rules.TriggerKind
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun locale(): Locale = LocalLocale.current.platformLocale

fun MatchType.label(): Int = when (this) {
    MatchType.EXACT -> R.string.match_exact
    MatchType.CONTAINS -> R.string.match_contains
    MatchType.STARTS_WITH -> R.string.match_starts
    MatchType.ENDS_WITH -> R.string.match_ends
    MatchType.WILDCARD -> R.string.match_wildcard
    MatchType.SIMILAR -> R.string.match_similar
    MatchType.REGEX -> R.string.match_regex
}

fun MatchType.description(): Int = when (this) {
    MatchType.EXACT -> R.string.match_exact_info
    MatchType.CONTAINS -> R.string.match_contains_info
    MatchType.STARTS_WITH -> R.string.match_starts_info
    MatchType.ENDS_WITH -> R.string.match_ends_info
    MatchType.WILDCARD -> R.string.match_wildcard_info
    MatchType.SIMILAR -> R.string.match_similar_info
    MatchType.REGEX -> R.string.match_regex_info
}

@Composable
fun ruleTitle(rule: Rule): String = rule.name.ifBlank {
    when (rule.kind) {
        TriggerKind.ANY -> stringResource(R.string.trigger_any)
        TriggerKind.FIRST_MESSAGE -> stringResource(R.string.trigger_first)
        TriggerKind.TEXT -> RuleEngine.keywords(rule.trigger).joinToString(", ").ifBlank { rule.trigger }
    }
}

@Composable
fun whoSummary(rule: Rule): String {
    val base = when (rule.chats) {
        ChatScope.DIRECT -> when (rule.contacts) {
            ContactFilter.EVERYONE -> stringResource(R.string.who_individuals)
            ContactFilter.SAVED -> stringResource(R.string.who_saved)
            ContactFilter.UNKNOWN -> stringResource(R.string.who_unknown)
        }

        ChatScope.GROUPS -> stringResource(R.string.who_groups)

        ChatScope.ALL -> stringResource(
            when (rule.contacts) {
                ContactFilter.EVERYONE -> R.string.who_both
                ContactFilter.SAVED -> R.string.who_groups_and_saved
                ContactFilter.UNKNOWN -> R.string.who_groups_and_unknown
            },
        )
    }
    val parts = mutableListOf(base)
    if (rule.only.isNotEmpty()) parts += pluralStringResource(R.plurals.only_count, rule.only.size, rule.only.size)
    if (rule.ignore.isNotEmpty()) parts += pluralStringResource(R.plurals.ignored_count, rule.ignore.size, rule.ignore.size)
    return parts.joinToString(", ")
}

@Composable
fun whenSummary(schedule: Schedule?): String {
    if (schedule == null) return stringResource(R.string.when_always)
    if (schedule.days.isEmpty()) return stringResource(R.string.days_required)
    val locale = locale()
    val days = when (schedule.days.size) {
        7 -> stringResource(R.string.every_day)

        else -> orderedDays(locale).filter { it.value in schedule.days }
            .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
    if (schedule.start == schedule.end) return stringResource(R.string.days_all_day, days)
    return stringResource(R.string.days_hours, days, formatMinute(schedule.start, locale), formatMinute(schedule.end, locale))
}

/** The rule's times, with a count for extra windows, and the phone states it needs. */
@Composable
fun ruleWhenSummary(rule: Rule): String {
    val windows = RuleEngine.times(rule)
    val time = if (windows.size > 1) stringResource(R.string.when_more, whenSummary(rule.schedule), windows.size - 1) else whenSummary(rule.schedule)
    val states = rule.phone.sortedBy { it.ordinal }.map { stringResource(it.label()) }
    return (listOf(time) + states).joinToString(", ")
}

fun PhoneState.label(): Int = when (this) {
    PhoneState.LOCKED -> R.string.phone_locked
    PhoneState.CHARGING -> R.string.phone_charging
    PhoneState.SILENT -> R.string.phone_silent
    PhoneState.DO_NOT_DISTURB -> R.string.phone_dnd
    PhoneState.CAR_MODE -> R.string.phone_car
}

/** The "More options" row: what is set, or the kinds of options inside. */
@Composable
fun moreSummary(rule: Rule): String {
    val parts = buildList {
        if (rule.chance < Rule.MAX_CHANCE) add(stringResource(R.string.chance_value, rule.chance))
        if (rule.notify) add(stringResource(R.string.alert_title))
        if (rule.label.isNotBlank()) add(rule.label)
        if (rule.apps.isNotEmpty()) add(appsSummary(rule.apps))
    }
    return parts.joinToString(", ").ifEmpty { stringResource(R.string.more_summary_none) }
}

@Composable
fun appsSummary(apps: Set<String>): String = listOf(
    "WHATSAPP" to R.string.chat_apps_whatsapp,
    "BUSINESS" to R.string.chat_apps_business,
    "CLONE" to R.string.chat_apps_clones,
).filter { it.first in apps }.map { stringResource(it.second) }.joinToString(", ")

@Composable
fun delaySummary(rule: Rule): String = when {
    rule.delayMax <= 0 -> stringResource(R.string.off)
    rule.delayMin == rule.delayMax -> pluralStringResource(R.plurals.seconds, rule.delayMax, rule.delayMax)
    else -> stringResource(R.string.seconds_range, rule.delayMin, rule.delayMax)
}

@Composable
fun rulePauseSummary(rule: Rule): String = when {
    rule.once -> stringResource(R.string.pause_once)
    rule.pauseUntil >= 0 -> stringResource(R.string.pause_until_value, formatMinute(rule.pauseUntil, locale()))
    else -> pauseSummary(rule.pauseMinutes)
}

@Composable
fun pauseSummary(minutes: Int): String = when {
    minutes <= 0 -> stringResource(R.string.off)
    minutes % (24 * 60) == 0 -> pluralStringResource(R.plurals.days, minutes / (24 * 60), minutes / (24 * 60))
    minutes % 60 == 0 -> pluralStringResource(R.plurals.hours, minutes / 60, minutes / 60)
    else -> pluralStringResource(R.plurals.minutes, minutes, minutes)
}

/** Week days starting from the locale's first day of the week. */
fun orderedDays(locale: Locale): List<DayOfWeek> {
    val first = java.time.temporal.WeekFields.of(locale).firstDayOfWeek
    return (0L until 7L).map { first.plus(it) }
}

fun formatMinute(minute: Int, locale: Locale): String =
    LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))

/** [text] with every match of the search [query] marked. Without a query it is the plain text. */
@Composable
fun highlighted(text: String, query: String): AnnotatedString {
    val ranges = RuleSearch.highlights(text, query)
    if (ranges.isEmpty()) return AnnotatedString(text)
    val style = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    return buildAnnotatedString {
        append(text)
        ranges.forEach { addStyle(style, it.first, it.last + 1) }
    }
}

/** [text] with its formatting marks shown as styles, and search matches on top. */
@Composable
fun formattedHighlighted(text: String, query: String): AnnotatedString {
    val marked = ReplyMarkup.parse(text)
    val ranges = RuleSearch.highlights(marked.text, query)
    if (marked.spans.isEmpty() && ranges.isEmpty()) return AnnotatedString(marked.text)
    val match = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    return buildAnnotatedString {
        append(marked.text)
        marked.spans.forEach { addStyle(markStyle(it.format), it.start, it.end) }
        ranges.forEach { addStyle(match, it.first, it.last + 1) }
    }
}

private fun markStyle(format: Format) = when (format) {
    Format.BOLD -> SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
    Format.ITALIC -> SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
    Format.STRIKE -> SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
    Format.MONO -> SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
}
