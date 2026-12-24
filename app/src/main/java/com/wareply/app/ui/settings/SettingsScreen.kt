// Settings: phone setup checks, replies, help and AI. Appearance and updates have their own files.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wareply.app.AppLanguage
import com.wareply.app.AppPrefs
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.ThemeMode
import com.wareply.app.battery.BrandGuide
import com.wareply.app.debug.DeveloperSection
import com.wareply.app.service.ChatPackages
import com.wareply.app.service.PendingReplies
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.help.brandName
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.ReleaseNote
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.update.Updates
import kotlinx.coroutines.launch

/** What Android currently allows WAReply to do; read again whenever the app comes back. */
data class PhoneStatus(
    val access: Boolean = false,
    val unrestrictedBattery: Boolean = false,
    val replyAlertsAvailable: Boolean = true,
    val backgroundAlertAvailable: Boolean = true,
)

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
fun SettingsScreen(
    status: PhoneStatus,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
    allowBackgroundNotification: () -> Unit,
    themeMode: ThemeMode,
    changeTheme: (ThemeMode) -> Unit,
    changeLanguage: (AppLanguage) -> Unit,
) {
    SubPage(stringResource(R.string.settings), null) {
        AppearanceRows(themeMode, changeTheme, changeLanguage)
        SectionHeader(stringResource(R.string.phone_setup))
        PhoneSetupRows(status, vm, openAccessSettings, allowBackgroundNotification)

        SectionHeader(stringResource(R.string.replies_section))
        ReplyRows(status, vm)

        SectionHeader(stringResource(R.string.help_section))
        HelpAndAiRows(vm)

        if (Updates.enabled) {
            SectionHeader(stringResource(R.string.updates))
            UpdateRows()
        }

        Box(Modifier.padding(top = Space.s)) {
            RowGroup(
                listOf({
                    SettingRow(Icons.Outlined.Info, stringResource(R.string.about), onClick = { vm.openScreen(Page.ABOUT) })
                }),
            )
        }

        if (BuildConfig.FAKE_CHAT) DeveloperSection()
    }
}

@Composable
private fun PhoneSetupRows(
    status: PhoneStatus,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
    allowBackgroundNotification: () -> Unit,
) {
    val context = LocalContext.current
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.NotificationsActive,
                    stringResource(R.string.notification_access),
                    stringResource(if (status.access) R.string.access_on else R.string.access_off),
                    onClick = openAccessSettings,
                    accent = Accent.HIGHLIGHT,
                )
            },
            {
                SettingRow(
                    Icons.Outlined.NotificationsActive,
                    stringResource(R.string.background_replies_title),
                    stringResource(if (status.backgroundAlertAvailable) R.string.background_replies_info else R.string.background_replies_allow),
                    onClick = allowBackgroundNotification,
                )
            },
            {
                SettingRow(
                    Icons.Outlined.BatteryChargingFull,
                    stringResource(R.string.battery),
                    stringResource(if (status.unrestrictedBattery) R.string.battery_on else R.string.battery_off),
                    onClick = { openBatterySettings(context) },
                    accent = Accent.HIGHLIGHT,
                )
            },
            {
                SettingRow(
                    Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.battery_guide_title),
                    stringResource(R.string.battery_guide_row, stringResource(brandName(BrandGuide.detect(Build.MANUFACTURER, Build.BRAND)))),
                    onClick = { vm.openScreen(Page.BATTERY) },
                )
            },
            {
                SettingRow(
                    Icons.Outlined.Build, stringResource(R.string.check_title), stringResource(R.string.check_subtitle),
                    onClick = { vm.openScreen(Page.CHECK) },
                )
            },
        ),
    )
}

@Composable
private fun ReplyRows(status: PhoneStatus, vm: AppViewModel) {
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

@Composable
private fun HelpAndAiRows(vm: AppViewModel) {
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.Link, stringResource(R.string.automation_title),
                    stringResource(R.string.automation_row),
                    onClick = { vm.openScreen(Page.AUTOMATION) }, accent = Accent.ACTION,
                )
            },
            {
                SettingRow(
                    Icons.Outlined.History, stringResource(R.string.log_title), stringResource(R.string.log_subtitle),
                    onClick = { vm.openScreen(Page.LOG) },
                )
            },
        ),
    )

    SectionHeader(stringResource(R.string.ai_section))
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.Link, stringResource(R.string.ai_title), stringResource(R.string.ai_row),
                    onClick = { vm.openScreen(Page.AI) },
                )
            },
            {
                SettingRow(
                    Icons.Outlined.Forum, stringResource(R.string.dialogflow_title), stringResource(R.string.dialogflow_row),
                    onClick = { vm.openScreen(Page.DIALOGFLOW) },
                )
            },
        ),
    )
}

/**
 * Opens WAReply's own app info page, where every phone keeps the app's battery setting. Falls back
 * to the list of all apps' battery optimization on phones without that page.
 */
internal fun openBatterySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            // Nothing to open on this device.
        }
    }
}
