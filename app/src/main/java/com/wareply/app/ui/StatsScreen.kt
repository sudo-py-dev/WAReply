// Statistics: today's counts, a 7-day chart of messages and replies, and the busiest rules.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.stats.DayCount
import com.wareply.app.stats.Stats
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** The received and replied series keep the same order as the labeled legend. */
private data class SeriesColors(val received: Color, val replied: Color)

private const val CHART_DAYS = 7
private const val TOP_RULES = 5

@Composable
fun StatsScreen(state: UiState, vm: AppViewModel, snackbar: SnackbarHostState) {
    val stats = state.stats ?: Stats()
    val today = LocalDate.now()
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    // The system picker chooses where the file goes, so an existing file is never overwritten silently.
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(vm::exportStats)
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = vm::back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.statistics)) },
                actions = {
                    IconButton(onClick = { export.launch("wareply-stats-$today.csv") }, enabled = stats.since != null) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.stats_export))
                    }
                },
            )
        },
    ) { padding ->
        DoodleBackground(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.l),
            ) {
                val day = stats.day(today)
                StatSummary(day, stats.totalReplies)
                val chartPeriod = pluralStringResource(R.plurals.days, CHART_DAYS, CHART_DAYS)
                SectionCard(stringResource(R.string.stats_last_days, chartPeriod)) {
                    if (stats.since == null) {
                        Hint(stringResource(R.string.stats_empty))
                    } else {
                        WeekChart(stats.lastDays(today, CHART_DAYS))
                    }
                }
                TopRules(stats, state)
                Hint(
                    stats.since?.let { since ->
                        val date = runCatching { LocalDate.parse(since) }.getOrNull()
                        date?.let {
                            stringResource(
                                R.string.stats_since,
                                it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale())),
                            )
                        }
                    }?.let { "$it ${stringResource(R.string.stats_privacy)}" } ?: stringResource(R.string.stats_privacy),
                )
                // At the end of the page, away from the export button, and in the error color.
                TextButton(
                    onClick = { confirmReset = true },
                    enabled = stats.since != null,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = UiSize.buttonPadding,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.stats_reset))
                }
            }
        }
    }
    if (confirmReset) {
        AlertDialog(
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { confirmReset = false },
            icon = { Icon(Icons.Outlined.RestartAlt, contentDescription = null) },
            title = { Text(stringResource(R.string.stats_reset_title)) },
            text = { Text(stringResource(R.string.stats_reset_text)) },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; vm.resetStats() }) { Text(stringResource(R.string.stats_reset_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun StatSummary(day: DayCount, total: Int) {
    val stats = listOf(
        stringResource(R.string.stats_messages_today) to day.received,
        stringResource(R.string.stats_replies_today) to day.replied,
        stringResource(R.string.stats_replies_total) to total,
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Give each card room for localized labels and large text.
        if (maxWidth < 328.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                stats.forEach { (label, value) -> StatTile(label, value, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                stats.forEach { (label, value) -> StatTile(label, value, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        // Numbers sit at the bottom, so they line up when one label wraps and another doesn't.
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(NumberFormat.getIntegerInstance(locale()).format(value), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/**
 * Grouped columns, messages then replies, one pair per day on a single shared scale.
 * Tapping a day shows its values; time runs toward the reading direction's end.
 */
@Composable
private fun WeekChart(days: List<Pair<LocalDate, DayCount>>) {
    val series = SeriesColors(received = MaterialTheme.colorScheme.secondary, replied = MaterialTheme.colorScheme.primary)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val locale = locale()
    var selected by remember(days.last().first) { mutableIntStateOf(days.lastIndex) }
    val top = niceTop(days.maxOf { maxOf(it.second.received, it.second.replied) })
    val numbers = NumberFormat.getIntegerInstance(locale)
    val summary = days.map { (date, count) -> dayLine(date, count) }

    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            LegendKey(series.received, stringResource(R.string.stats_messages))
            LegendKey(series.replied, stringResource(R.string.stats_replies))
        }
        val (date, count) = days[selected]
        Text(dayLine(date, count), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Column(Modifier.weight(1f)) {
                Canvas(
                    Modifier.fillMaxWidth().height(UiSize.chartHeight)
                        .semantics { contentDescription = summary.joinToString("\n") }
                        .pointerInput(days, rtl) {
                            detectTapGestures { tap ->
                                val slot = (tap.x / (size.width / days.size)).toInt().coerceIn(0, days.lastIndex)
                                selected = if (rtl) days.lastIndex - slot else slot
                            }
                        },
                ) {
                    val slot = size.width / days.size
                    val bar = minOf(12.dp.toPx(), (slot - 8.dp.toPx()) / 2)
                    val gap = 2.dp.toPx()
                    val radius = 4.dp.toPx()
                    val hairline = 1.dp.toPx()
                    // Gridlines at the top tick and the baseline only: the readout carries exact values.
                    drawLine(grid, Offset(0f, hairline / 2), Offset(size.width, hairline / 2), hairline)
                    drawLine(grid, Offset(0f, size.height - hairline / 2), Offset(size.width, size.height - hairline / 2), hairline)
                    days.forEachIndexed { index, (_, value) ->
                        val position = if (rtl) days.lastIndex - index else index
                        val center = slot * position + slot / 2
                        if (index == selected) {
                            drawRoundRect(
                                grid.copy(alpha = 0.35f), Offset(slot * position + gap, 0f),
                                Size(slot - 2 * gap, size.height), CornerRadius(radius),
                            )
                        }
                        // Messages come first in reading order, so in RTL they sit on the right.
                        val firstX = if (rtl) center + gap / 2 else center - gap / 2 - bar
                        val secondX = if (rtl) center - gap / 2 - bar else center + gap / 2
                        column(firstX, bar, value.received / top.toFloat(), radius, series.received)
                        column(secondX, bar, value.replied / top.toFloat(), radius, series.replied)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = Space.xs)) {
                    days.forEachIndexed { index, (day, _) ->
                        Text(
                            day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
            // The one scale tick: the value the top gridline stands for.
            Text(
                numbers.format(top), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A column with a rounded data end and a square foot on the baseline. Zero draws nothing. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.column(x: Float, width: Float, share: Float, radius: Float, color: Color) {
    if (share <= 0f) return
    val height = (size.height * share).coerceAtLeast(radius)
    val top = size.height - height
    val corner = CornerRadius(radius)
    val path = Path().apply {
        addRoundRect(RoundRect(x, top, x + width, size.height, corner, corner, CornerRadius.Zero, CornerRadius.Zero))
    }
    drawPath(path, color)
}

/** The smallest 1, 2 or 5 step at or above [max], so the top tick is a round number. */
internal fun niceTop(max: Int): Int {
    if (max <= 1) return 1
    var step = 1
    while (true) {
        for (factor in intArrayOf(1, 2, 5)) {
            val candidate = step.toLong() * factor
            if (candidate >= max) return candidate.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        if (step > Int.MAX_VALUE / 10) return Int.MAX_VALUE
        step *= 10
    }
}

@Composable
private fun dayLine(date: LocalDate, count: DayCount): String {
    val day = date.format(DateTimeFormatter.ofPattern("EEE d MMM", locale()))
    return stringResource(
        R.string.stats_day_line, day,
        pluralStringResource(R.plurals.stats_messages_count, count.received, count.received),
        pluralStringResource(R.plurals.stats_replies_count, count.replied, count.replied),
    )
}

@Composable
private fun LegendKey(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Box(Modifier.size(UiSize.legendSwatch).background(color, RoundedCornerShape(UiSize.legendCorner)))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TopRules(stats: Stats, state: UiState) {
    val top = stats.topRules().take(TOP_RULES)
    if (top.isEmpty()) return
    val numbers = NumberFormat.getIntegerInstance(locale())
    CardSurface {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.l)) {
            Text(
                stringResource(R.string.stats_top_rules), Modifier.padding(horizontal = Space.l).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            top.forEachIndexed { index, (id, count) ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                val rule = state.settings.rules.firstOrNull { it.id == id }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget).padding(horizontal = Space.l, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.l),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            rule?.let { ruleTitle(it) } ?: stringResource(R.string.stats_deleted_rule),
                            style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (rule == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        // A follow-up's keyword alone ("1") says little, so name the rule it answers after.
                        val parent = rule?.parentId?.let { id -> state.settings.rules.firstOrNull { it.id == id } }
                        if (parent != null) {
                            Text(
                                stringResource(R.string.after_rule, ruleTitle(parent)), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(numbers.format(count), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
