// Settings: phone setup checks, GitHub updates (github flavor only) and About.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Build
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.dp
import com.wareply.app.AppPrefs
import com.wareply.app.BuildConfig
import com.wareply.app.battery.BrandGuide
import com.wareply.app.R
import com.wareply.app.crash.CrashReportActivity
import com.wareply.app.debug.DeveloperSection
import com.wareply.app.update.GitHubUpdates
import com.wareply.app.update.Updates
import com.wareply.app.ui.theme.Space
import kotlinx.coroutines.launch

/** What Android currently allows WAReply to do; read again whenever the app comes back. */
data class PhoneStatus(val access: Boolean = false, val unrestrictedBattery: Boolean = false)

/** A page with a back arrow, a title and a scrolling column of content. */
@Composable
fun SubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(title) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.s),
                content = content,
            )
        }
    }
}

/** A small heading above a group of settings rows. */
@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        Modifier.padding(start = Space.l, top = Space.l, bottom = Space.xs).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

/**
 * One settings row: an icon, a title, an optional line under it, and whatever sits at the end
 * (a switch, a button or a chevron). Rows with [onClick] are tappable as a whole.
 */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = { if (onClick != null) Chevron() },
) {
    RowLayout(
        icon, title, supporting,
        if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
        trailing,
    )
}

@Composable
private fun RowLayout(
    icon: ImageVector,
    title: String,
    supporting: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            supporting?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

@Composable
fun Chevron() {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A row whose switch is the whole row, so the target is large and TalkBack reads one control. */
@Composable
fun SwitchRow(icon: ImageVector, title: String, supporting: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    RowLayout(icon, title, supporting, Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun SettingsScreen(status: PhoneStatus, vm: AppViewModel, openAccessSettings: () -> Unit) {
    val context = LocalContext.current
    SubPage(stringResource(R.string.settings), vm::back) {
        SectionHeader(stringResource(R.string.phone_setup))
        RowGroup(
            listOf(
                {
                    SettingRow(
                        Icons.Outlined.NotificationsActive,
                        stringResource(R.string.notification_access),
                        stringResource(if (status.access) R.string.access_on else R.string.access_off),
                        onClick = openAccessSettings,
                    )
                },
                {
                    SettingRow(
                        Icons.Outlined.BatteryChargingFull,
                        stringResource(R.string.battery),
                        stringResource(if (status.unrestrictedBattery) R.string.battery_on else R.string.battery_off),
                        onClick = { openBatterySettings(context) },
                    )
                },
            ),
        )

        SectionHeader(stringResource(R.string.help_section))
        RowGroup(
            listOf(
                {
                    SettingRow(Icons.Outlined.Build, stringResource(R.string.check_title), stringResource(R.string.check_subtitle),
                        onClick = { vm.openScreen(Page.CHECK) })
                },
                {
                    SettingRow(Icons.Outlined.BatteryChargingFull, stringResource(R.string.battery_guide_title),
                        stringResource(R.string.battery_guide_row, stringResource(brandName(BrandGuide.detect(Build.MANUFACTURER, Build.BRAND)))),
                        onClick = { vm.openScreen(Page.BATTERY) })
                },
                {
                    SettingRow(Icons.Outlined.Link, stringResource(R.string.automation_title),
                        stringResource(R.string.automation_row),
                        onClick = { vm.openScreen(Page.AUTOMATION) })
                },
                {
                    SettingRow(Icons.Outlined.History, stringResource(R.string.log_title), stringResource(R.string.log_subtitle),
                        onClick = { vm.openScreen(Page.LOG) })
                },
            ),
        )

        if (BuildConfig.WEB_REPLY) {
            SectionHeader(stringResource(R.string.ai_section))
            RowGroup(
                listOf(
                    {
                        SettingRow(Icons.Outlined.Link, stringResource(R.string.ai_title), stringResource(R.string.ai_row),
                            onClick = { vm.openScreen(Page.AI) })
                    },
                ),
            )
        }

        if (Updates.enabled) {
            SectionHeader(stringResource(R.string.updates))
            UpdateRows()
        }

        SectionHeader(stringResource(R.string.about))
        RowGroup(
            listOf(
                {
                    SettingRow(Icons.Outlined.Info, stringResource(R.string.version),
                        stringResource(R.string.version_value, ltr(BuildConfig.VERSION_NAME), stringResource(flavorName())))
                },
                { SettingRow(Icons.Outlined.PrivacyTip, stringResource(R.string.privacy_policy), onClick = { vm.openScreen(Page.PRIVACY) }) },
                { SettingRow(Icons.Outlined.Description, stringResource(R.string.licenses), onClick = { vm.openScreen(Page.LICENSES) }) },
                {
                    SettingRow(Icons.Outlined.BugReport, stringResource(R.string.crash_reports),
                        onClick = { context.startActivity(CrashReportActivity.intent(context)) })
                },
                {
                    SettingRow(Icons.Outlined.Code, stringResource(R.string.source_code), stringResource(R.string.source_code_info),
                        onClick = { openLink(context, "https://github.com/${GitHubUpdates.REPO}") }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            ),
        )

        if (BuildConfig.FAKE_CHAT) DeveloperSection()
    }
}

/** The automatic-check switch and a row that checks, downloads and installs on request. */
@Composable
private fun UpdateRows() {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(prefs.autoUpdate) }
    val version = ltr(Updates.release?.version?.toString().orEmpty())
    RowGroup(
        listOf(
            {
                SwitchRow(Icons.Outlined.Update, stringResource(R.string.auto_update), stringResource(R.string.auto_update_info), auto) {
                    auto = it
                    prefs.autoUpdate = it
                }
            },
            {
                val busy = Updates.status == Updates.Status.CHECKING || Updates.status == Updates.Status.DOWNLOADING
                val download = Updates.status == Updates.Status.AVAILABLE && Updates.canInstall
                val install = Updates.status == Updates.Status.READY
                SettingRow(
                    Icons.Outlined.SystemUpdate,
                    stringResource(when {
                        download -> R.string.update_download
                        install -> R.string.update_install
                        else -> R.string.check_updates
                    }),
                    when (Updates.status) {
                        Updates.Status.IDLE -> stringResource(R.string.update_idle)
                        Updates.Status.CHECKING -> stringResource(R.string.update_checking)
                        Updates.Status.UP_TO_DATE -> stringResource(R.string.update_latest)
                        Updates.Status.AVAILABLE ->
                            if (Updates.canInstall) stringResource(R.string.update_available, version)
                            else stringResource(R.string.update_debug, version)
                        Updates.Status.DOWNLOADING -> stringResource(R.string.update_downloading, version)
                        Updates.Status.READY -> stringResource(R.string.update_ready, version)
                        Updates.Status.FAILED -> stringResource(R.string.update_failed)
                    },
                    onClick = if (busy) null else ({
                        when {
                            download -> scope.launch { Updates.download(context) }
                            install -> Updates.install(context)
                            else -> scope.launch { Updates.check(prefs) }
                        }
                    }),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) else Chevron()
                }
            },
        ),
    )
}

/** Asks to download a newer version found by the automatic check. */
@Composable
fun UpdateDialog() {
    val release = Updates.release ?: return
    if (!Updates.promptVisible) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloading = Updates.status == Updates.Status.DOWNLOADING
    val ready = Updates.status == Updates.Status.READY
    AlertDialog(
        onDismissRequest = { if (!downloading) Updates.hidePrompt() },
        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        title = { Text(stringResource(R.string.update_title, ltr(release.version.toString()))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Text(
                    stringResource(
                        when (Updates.status) {
                            Updates.Status.READY -> R.string.update_ready_info
                            Updates.Status.FAILED -> R.string.update_failed
                            else -> R.string.update_info
                        },
                    ),
                )
                if (downloading) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = !downloading,
                onClick = { if (ready) Updates.install(context) else scope.launch { Updates.download(context) } },
            ) { Text(stringResource(if (ready) R.string.update_install else R.string.update_download)) }
        },
        dismissButton = {
            TextButton(enabled = !downloading, onClick = Updates::hidePrompt) { Text(stringResource(R.string.later)) }
        },
    )
}

private fun flavorName(): Int = when (BuildConfig.FLAVOR) {
    "fdroid" -> R.string.flavor_fdroid
    "play" -> R.string.flavor_play
    else -> R.string.flavor_github
}

internal fun openBatterySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        openAppDetails(context)
    }
}

private fun openAppDetails(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    } catch (_: ActivityNotFoundException) {
        // Nothing to open on this device.
    }
}

/** Opens a fixed https link in the browser; never a link taken from messages or rules. */
fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        // No browser installed.
    }
}

/**
 * Keeps a version like 0.1.0-alpha.1 in one left-to-right run inside Hebrew or Arabic text,
 * so its parts are not reordered.
 */
internal fun ltr(text: String): String = "\u2066$text\u2069"
