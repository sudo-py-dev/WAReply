// Help pages: the reply log, and a check that finds why replies are not sent.
package com.wareply.app.ui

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
import com.wareply.app.AppPrefs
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

private fun Verdict.label(): Int = when (this) {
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

private val IncomingShape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
private val OutgoingShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)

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
            shape = IncomingShape, color = colors.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(0.82f).align(Alignment.Start),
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
            shape = OutgoingShape,
            color = if (sent) colors.primaryContainer else colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(0.82f).align(Alignment.End),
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
                    if (sent) Icon(Icons.Outlined.DoneAll, contentDescription = null, Modifier.size(16.dp), tint = colors.primary)
                }
            }
        }
        // The log keeps no message text, so the stored verdict stays in the bubble; the check page can test a message.
        if (hasWhy(entry.outcome)) TextButton(onClick = why, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.log_why)) }
    }
}

/** A reply needs no explanation; every other outcome can offer one. */
internal fun hasWhy(outcome: Outcome): Boolean = outcome != Outcome.REPLIED

/** What to fix when replies are not sent, and a way to test a message against the rules. */
@Composable
fun CheckupScreen(state: UiState, phone: PhoneStatus, vm: AppViewModel, openAccessSettings: () -> Unit) {
    val context = LocalContext.current
    var round by rememberSaveable { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf(emptyList<LogEntry>()) }
    val connected by ReplyListener.connection.collectAsStateWithLifecycle()
    val prefs = remember(context) { AppPrefs(context) }
    LaunchedEffect(round, phone, connected) { recent = withContext(Dispatchers.IO) { ReplyLogStore(context.applicationContext).readForCheckup() } }
    val rules = state.settings.rules
    val findings = remember(round, recent, phone, connected, state.settings) {
        Checkup.diagnose(
            PhoneFacts(
                access = ReplyListener.accessGranted(context),
                listenerConnected = connected,
                automationOn = state.settings.enabled,
                activeRules = rules.count { it.enabled && RuleEngine.problems(it).isEmpty() },
                unrestrictedBattery = phone.unrestrictedBattery,
                whatsappInstalled = (BuildConfig.FAKE_CHAT && prefs.fakeChatOnly) || whatsappInstalled(context.packageManager),
                recent = recent,
                replyAlertsBlocked = prefs.pendingNotifications && !PendingReplies.alertsAvailable(context),
            ),
        )
    }
    SubPage(stringResource(R.string.check_title), vm::back) {
        if (findings.isEmpty()) {
            SettingRow(Icons.Outlined.CheckCircle, stringResource(R.string.check_good))
        } else {
            SectionHeader(stringResource(R.string.check_problems))
            RowGroup(
                findings.map<Finding, @Composable () -> Unit> { finding ->
                    {
                        val (title, fix) = finding.text()
                        SettingRow(
                            Icons.Outlined.ErrorOutline,
                            stringResource(title),
                            stringResource(fix),
                            onClick = when (finding) {
                                Finding.ACCESS_OFF -> openAccessSettings

                                Finding.LISTENER_DISCONNECTED -> (
                                    {
                                        ReplyListener.reconnect(context)
                                        round += 1
                                    }
                                    )

                                Finding.BATTERY_RESTRICTED -> ({ openBatterySettings(context) })

                                Finding.REPLY_ALERTS_BLOCKED -> ({ PendingReplies.openAlertSettings(context) })

                                else -> null
                            },
                        )
                    }
                },
            )
        }
        if (Finding.WHATSAPP_MISSING !in findings && !BuildConfig.ISOLATED_FAKE_CHAT) {
            Hint(stringResource(R.string.check_whatsapp_notifications))
        }
        TextButton(
            contentPadding = UiSize.buttonPadding,
            onClick = { round++ },
        ) { Text(stringResource(R.string.check_again)) }
        MessageTester(state)
    }
}

private fun Finding.text(): Pair<Int, Int> = when (this) {
    Finding.ACCESS_OFF -> R.string.finding_access_off to R.string.finding_access_off_fix
    Finding.WHATSAPP_MISSING -> R.string.finding_whatsapp to R.string.finding_whatsapp_fix
    Finding.LISTENER_DISCONNECTED -> R.string.finding_listener to R.string.finding_listener_fix
    Finding.AUTOMATION_OFF -> R.string.finding_automation_off to R.string.finding_automation_off_fix
    Finding.NO_ACTIVE_RULES -> R.string.finding_no_rules to R.string.finding_no_rules_fix
    Finding.NO_REPLY_BUTTON -> R.string.finding_no_button to R.string.finding_no_button_fix
    Finding.BATTERY_RESTRICTED -> R.string.finding_battery to R.string.finding_battery_fix
    Finding.REPLY_ALERTS_BLOCKED -> R.string.pending_alerts_blocked to R.string.pending_alerts_blocked_info
    Finding.SHEET_STALE -> R.string.finding_sheet_stale to R.string.finding_sheet_stale_fix
}

private fun whatsappInstalled(packages: PackageManager): Boolean =
    listOf("com.whatsapp", "com.whatsapp.w4b").any {
        try {
            packages.getPackageInfo(it, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

/** Runs a typed message through the real rules and shows each rule's verdict. */
@Composable
private fun MessageTester(state: UiState) {
    val context = LocalContext.current
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) java.util.Locale.ENGLISH else locales[0]
    var message by rememberSaveable { mutableStateOf("") }
    var sender by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<List<Pair<Rule, Verdict>>?>(null) }
    var ranChat by remember { mutableStateOf<Conversation?>(null) }
    SectionHeader(stringResource(R.string.test_title))
    Hint(stringResource(R.string.test_info))
    ChatTextField(
        value = message,
        onValueChange = { message = it.take(Rule.MAX_MESSAGE); result = null },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.test_message)) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    )
    ChatTextField(
        value = sender,
        onValueChange = { sender = it.take(Rule.MAX_NAME_ENTRY); result = null },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.test_sender)) },
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Checkbox(checked = group, onCheckedChange = { group = it; result = null })
        Text(stringResource(R.string.test_group))
    }
    Button(
        contentPadding = UiSize.buttonPadding,
        enabled = message.isNotBlank(),
        onClick = {
            val name = sender.trim().ifEmpty { null }
            val chat = Conversation(
                group = group,
                title = if (group) "Test" else null,
                sender = name ?: "Test",
                number = name?.let(RuleEngine::phoneNumber),
            )
            ranChat = chat
            result = RuleEngine.explain(
                state.settings.rules, chat, message, LocalDateTime.now(), System.currentTimeMillis(),
                HistoryStore(context.applicationContext),
                com.wareply.app.service.DeviceState.read(context),
            )
        },
    ) { Text(stringResource(R.string.test_run)) }
    result?.let { explained ->
        val winner = explained.firstOrNull { it.second == Verdict.MATCH }?.first
        Text(
            when {
                state.settings.rules.isEmpty() -> stringResource(R.string.test_no_rules)
                winner != null && winner.silent -> stringResource(R.string.test_exception, ruleTitle(winner))
                winner != null -> stringResource(R.string.test_reply, ruleTitle(winner))
                else -> stringResource(R.string.test_no_reply)
            },
            style = MaterialTheme.typography.titleMedium,
        )
        val appPrefs = remember { AppPrefs(context.applicationContext) }
        AppFilters.check(appPrefs.neverReply, appPrefs.optOutWord, appPrefs.optInWord, message)?.let { filter ->
            Hint(
                stringResource(
                    when (filter) {
                        AppFilter.NEVER_REPLY -> R.string.test_never_reply
                        AppFilter.STOP -> R.string.test_opt_out_stop
                        AppFilter.RESUME -> R.string.test_opt_out_resume
                    },
                ),
            )
        }
        val preview = winner?.takeIf { !it.silent }?.let { won ->
            ranChat?.let { RuleEngine.plan(won, it, message, LocalDateTime.now(), locale, kotlin.random.Random.Default) }
        }
        if (preview != null) {
            SectionHeader(stringResource(R.string.test_preview))
            preview.texts.filter {
                it.isNotBlank()
            }.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = Space.xs)) }
            if (preview.delaySeconds > 0) Hint(pluralStringResource(R.plurals.seconds, preview.delaySeconds, preview.delaySeconds))
        }
        if (explained.isNotEmpty()) {
            SectionHeader(stringResource(R.string.test_rules))
            explained.forEach { (rule, verdict) ->
                Column(Modifier.fillMaxWidth().padding(vertical = Space.xs)) {
                    Text(ruleTitle(rule), style = MaterialTheme.typography.titleSmall)
                    Hint(stringResource(verdict.label()))
                }
            }
        }
    }
}
