// Statistics: today's counts, a 7-day chart of messages and replies, and the busiest rules.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.stats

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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.ToastHost
import com.wareply.app.ui.components.locale
import com.wareply.app.ui.components.ruleTitle
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private const val TOP_RULES = 5

@Composable
fun StatsScreen(state: UiState, vm: AppViewModel, snackbar: SnackbarHostState) {
    val stats = state.stats ?: state.statsCache ?: Stats()
    val today = LocalDate.now()
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    // The system picker chooses where the file goes, so an existing file is never overwritten silently.
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(vm::exportStats)
    }
    Scaffold(
        snackbarHost = { ToastHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.statistics)) },
                actions = {
                    IconButton(onClick = { export.launch("wareply-stats-$today.csv") }, enabled = stats.since != null) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.stats_export))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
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
        ChatDialog(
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
        if (maxWidth < UiSize.statRowMinWidth * LocalDensity.current.fontScale) {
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
