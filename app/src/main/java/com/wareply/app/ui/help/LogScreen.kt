// The reply log: each message with its answer, laid out as a chat.
package com.wareply.app.ui.help

import android.content.pm.PackageManager
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.check.Checkup
import com.wareply.app.check.Finding
import com.wareply.app.check.PhoneFacts
import com.wareply.app.rules.AppFilter
import com.wareply.app.rules.AppFilters
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.Verdict
import com.wareply.app.service.PendingReplies
import com.wareply.app.service.ReplyListener
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.EmptyNote
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.BubbleShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

internal fun Outcome.label(): Int = when (this) {
    Outcome.REPLIED -> R.string.outcome_replied
    Outcome.AUTOMATION_OFF -> R.string.outcome_automation_off
    Outcome.COOLDOWN -> R.string.outcome_cooldown
    Outcome.RATE_LIMIT -> R.string.outcome_rate_limit
    Outcome.NO_RULE -> R.string.outcome_no_rule
    Outcome.NO_REPLY_BUTTON -> R.string.outcome_no_button
    Outcome.EXCEPTION -> R.string.outcome_exception
    Outcome.FILTERED -> R.string.outcome_filtered
    Outcome.OPTED_OUT -> R.string.outcome_opted_out
    Outcome.PARTIAL_REPLY -> R.string.outcome_partial
}

internal fun Verdict.label(): Int = when (this) {
    Verdict.MATCH -> R.string.verdict_match
    Verdict.DISABLED -> R.string.verdict_disabled
    Verdict.SNOOZED -> R.string.verdict_snoozed
    Verdict.INVALID -> R.string.verdict_invalid
    Verdict.NOT_NEW_CHAT -> R.string.verdict_not_new
    Verdict.OUTSIDE_SCHEDULE -> R.string.verdict_schedule
    Verdict.PHONE_STATE -> R.string.verdict_phone
    Verdict.CHAT_NOT_ALLOWED -> R.string.verdict_chat
    Verdict.PAUSED -> R.string.verdict_paused
    Verdict.NO_TEXT_MATCH -> R.string.verdict_no_text
    Verdict.SKIPPED_BY_CHANCE -> R.string.verdict_chance
}

/** Recent messages and what WAReply did with each. */
@Composable
fun LogScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val store = remember { ReplyLogStore(context.applicationContext) }
    var entries by remember { mutableStateOf<List<LogEntry>?>(null) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { entries = withContext(Dispatchers.IO) { store.read() } }
    SubPage(stringResource(R.string.log_title), vm::back, spacing = Space.m) {
        Hint(stringResource(R.string.log_info))
        val list = entries
        when {
            list == null -> LinearProgressIndicator(Modifier.fillMaxWidth())

            list.isEmpty() -> CardSurface {
                EmptyNote(Icons.Outlined.History, stringResource(R.string.log_empty), Modifier.padding(horizontal = Space.m))
            }

            else -> {
                TextButton(onClick = { confirm = true }) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null)
                    Text(stringResource(R.string.log_clear), Modifier.padding(start = Space.s))
                }
                val days = remember(list) {
                    val zone = ZoneId.systemDefault()
                    list.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
                }
                days.values.forEach { day ->
                    DayChip(DateUtils.formatDateTime(context, day.first().at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH))
                    day.forEach { entry -> LogThread(entry) { vm.openScreen(Page.CHECK) } }
                }
            }
        }
    }
    if (confirm) {
        ChatDialog(
            onDismissRequest = { confirm = false },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
            title = { Text(stringResource(R.string.log_clear_title)) },
            text = { Text(stringResource(R.string.log_clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    store.clear()
                    entries = emptyList()
                }) { Text(stringResource(R.string.log_clear)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The date between two days of the log, as a small centered pill. */
@Composable
private fun DayChip(text: String) {
    Box(Modifier.fillMaxWidth().padding(top = Space.s), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Text(
                text, Modifier.padding(horizontal = Space.m, vertical = Space.xs),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** How much of the line a bubble may fill, so both sides read apart. */
private const val BUBBLE_WIDTH = 0.82f

/**
 * One message as a small conversation: the message that arrived on the start side, and what WAReply did about it on the end side.
 * The log keeps no message text, so the first bubble only says who wrote and when.
 */
@Composable
private fun LogThread(entry: LogEntry, why: () -> Unit) {
    val context = LocalContext.current
    val time = DateUtils.formatDateTime(context, entry.at, DateUtils.FORMAT_SHOW_TIME)
    val colors = MaterialTheme.colorScheme
    val sent = entry.outcome == Outcome.REPLIED || entry.outcome == Outcome.PARTIAL_REPLY
    val problem = entry.outcome == Outcome.NO_REPLY_BUTTON || entry.outcome == Outcome.PARTIAL_REPLY ||
        (entry.outcome == Outcome.REPLIED && entry.fallback) || entry.stale
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Surface(
            shape = BubbleShape.received, color = colors.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(BUBBLE_WIDTH).align(Alignment.Start),
        ) {
            Column(Modifier.padding(horizontal = Space.m, vertical = Space.s).semantics(mergeDescendants = true) {}) {
                Text(
                    entry.chat.ifBlank { stringResource(R.string.log_unknown_chat) },
                    style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content),
                    color = colors.primary,
                )
                Text(stringResource(R.string.log_message_in), style = MaterialTheme.typography.bodyMedium)
                Text(time, Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Surface(
            shape = BubbleShape.sent,
            color = if (sent) colors.primaryContainer else colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(BUBBLE_WIDTH).align(Alignment.End),
        ) {
            Column(Modifier.padding(horizontal = Space.m, vertical = Space.s).semantics(mergeDescendants = true) {}) {
                Text(
                    stringResource(entry.outcome.label()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (problem) colors.error else colors.onSurface,
                )
                entry.ruleName?.takeIf { it.isNotBlank() }?.let { Hint(stringResource(R.string.log_rule, "\u2068$it\u2069")) }
                entry.verdict?.let { Hint(stringResource(it.label())) }
                if (entry.outcome == Outcome.PARTIAL_REPLY) Hint(stringResource(R.string.log_parts_sent, entry.partsSent, entry.partsTotal))
                if (entry.outcome == Outcome.REPLIED && entry.fallback) Hint(stringResource(R.string.log_fallback))
                if (entry.stale) Hint(stringResource(R.string.log_stale))
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(time, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    if (sent) Icon(Icons.Outlined.DoneAll, contentDescription = null, Modifier.size(UiSize.iconXs), tint = colors.primary)
                }
            }
        }
        // The log keeps no message text, so the stored verdict stays in the bubble; the check page can test a message.
        if (hasWhy(entry.outcome)) TextButton(onClick = why, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.log_why)) }
    }
}

/** A reply needs no explanation; every other outcome can offer one. */
internal fun hasWhy(outcome: Outcome): Boolean = outcome != Outcome.REPLIED
