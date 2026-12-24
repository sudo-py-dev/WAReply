// Finds why replies are not sent, with a button that fixes each reason.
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
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.settings.PhoneStatus
import com.wareply.app.ui.settings.openBatterySettings
import com.wareply.app.ui.theme.BubbleShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** What to fix when replies are not sent, and a way to test a message against the rules. */
@Composable
fun CheckupScreen(state: UiState, phone: PhoneStatus, vm: AppViewModel, openAccessSettings: () -> Unit) {
    val context = LocalContext.current
    var round by rememberSaveable { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf(emptyList<LogEntry>()) }
    val connected by ReplyListener.connection.collectAsStateWithLifecycle()
    val prefs = remember(context) { ReplyPrefs(context) }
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

internal fun Finding.text(): Pair<Int, Int> = when (this) {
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
