// Settings, Replies: the pages that apply to every rule, and the notification for waiting replies.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.wareply.app.R
import com.wareply.app.service.ChatPackages
import com.wareply.app.service.PendingReplies
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SwitchRow
import kotlinx.coroutines.launch

/**
 * Turns on the notification for waiting replies. On Android 13 and later it asks for permission to
 * post notifications first. Android can also block alerts after the preference is enabled.
 */
@Composable
private fun PendingNotificationsRow() {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    fun granted() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var on by remember { mutableStateOf(prefs.pendingNotifications) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        prefs.pendingNotifications = allowed
        on = allowed
    }
    SwitchRow(Icons.Outlined.NotificationsActive, stringResource(R.string.pending_setting), stringResource(R.string.pending_setting_info), on) { wanted ->
        if (wanted && Build.VERSION.SDK_INT >= 33 && !granted()) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            prefs.pendingNotifications = wanted
            on = wanted
        }
    }
}

@Composable
internal fun ReplyRows(status: PhoneStatus, vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    RowGroup(
        buildList<@Composable () -> Unit> {
            add { PendingNotificationsRow() }
            if (!status.replyAlertsAvailable) {
                add {
                    SettingRow(
                        Icons.Outlined.NotificationsActive,
                        stringResource(R.string.pending_alerts_blocked),
                        stringResource(R.string.pending_alerts_blocked_info),
                        onClick = { PendingReplies.openAlertSettings(context) },
                    )
                }
            }
        },
    )
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.Schedule, stringResource(R.string.rule_defaults_title),
                    stringResource(R.string.rule_defaults_summary), onClick = { vm.openScreen(Page.RULE_DEFAULTS) },
                )
            },
            {
                SettingRow(
                    Icons.Outlined.Speed, stringResource(R.string.reply_safeguards_title),
                    stringResource(R.string.reply_safeguards_summary), onClick = { vm.openScreen(Page.REPLY_SAFEGUARDS) },
                )
            },
            {
                val sources = prefs.chatSources
                SettingRow(
                    Icons.Outlined.Apps, stringResource(R.string.chat_apps_title),
                    if (sources == ChatPackages.Sources.DEFAULT) {
                        stringResource(R.string.chat_apps_row_all)
                    } else {
                        stringResource(R.string.chat_apps_row, sources.enabledCount)
                    },
                    onClick = { vm.openScreen(Page.CHAT_APPS) },
                )
            },
        ),
    )
}
