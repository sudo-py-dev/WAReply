// Settings: phone setup checks, GitHub updates (github flavor only) and About.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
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
import androidx.compose.material3.Surface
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.unit.dp
import com.wareply.app.AppPrefs
import com.wareply.app.AppLanguage
import com.wareply.app.ThemeMode
import com.wareply.app.BuildConfig
import com.wareply.app.battery.BrandGuide
import com.wareply.app.R
import com.wareply.app.debug.DeveloperSection
import com.wareply.app.update.Updates
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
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
                Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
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
        modifier.fillMaxWidth().heightIn(min = UiSize.listRowMinHeight).padding(horizontal = Space.m, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(Space.s),
                tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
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

/**
 * Turns on the notification for waiting replies. On Android 13 and later it asks for permission to
 * post notifications first, and stays off when the user says no.
 */
@Composable
private fun PendingNotificationsRow() {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    fun granted() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var on by remember { mutableStateOf(prefs.pendingNotifications && granted()) }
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

/** A row whose switch is the whole row, so the target is large and TalkBack reads one control. */
@Composable
fun SwitchRow(
    icon: ImageVector,
    title: String,
    supporting: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    RowLayout(icon, title, supporting, Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)) {
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun SettingsScreen(
    status: PhoneStatus,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
    themeMode: ThemeMode,
    changeTheme: (ThemeMode) -> Unit,
    changeLanguage: (AppLanguage) -> Unit,
) {
    val context = LocalContext.current
    SubPage(stringResource(R.string.settings), vm::back) {
        AppearanceRows(themeMode, changeTheme, changeLanguage)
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
                {
                    SettingRow(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.battery_guide_title),
                        stringResource(R.string.battery_guide_row, stringResource(brandName(BrandGuide.detect(Build.MANUFACTURER, Build.BRAND)))),
                        onClick = { vm.openScreen(Page.BATTERY) })
                },
                {
                    SettingRow(Icons.Outlined.Build, stringResource(R.string.check_title), stringResource(R.string.check_subtitle),
                        onClick = { vm.openScreen(Page.CHECK) })
                },
            ),
        )

        SectionHeader(stringResource(R.string.replies_section))
        RowGroup(listOf({ PendingNotificationsRow() }))

        SectionHeader(stringResource(R.string.help_section))
        RowGroup(
            listOf(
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

        Box(Modifier.padding(top = Space.s)) {
            RowGroup(listOf({
                SettingRow(Icons.Outlined.Info, stringResource(R.string.about),
                    stringResource(R.string.app_name), onClick = { vm.openScreen(Page.ABOUT) })
            }))
        }

        if (BuildConfig.FAKE_CHAT) DeveloperSection()
    }
}

@Composable
private fun AppearanceRows(mode: ThemeMode, changeTheme: (ThemeMode) -> Unit, changeLanguage: (AppLanguage) -> Unit) {
    val language = AppLanguage.current(LocalContext.current)
    var picker by rememberSaveable { mutableStateOf<Int?>(null) }
    SectionHeader(stringResource(R.string.appearance))
    RowGroup(listOf(
        {
            SettingRow(Icons.Outlined.Palette, stringResource(R.string.theme_mode), stringResource(mode.label),
                onClick = { picker = R.string.theme_mode })
        },
        {
            SettingRow(Icons.Outlined.Language, stringResource(R.string.app_language), stringResource(language.label),
                onClick = { picker = R.string.app_language })
        },
    ))
    picker?.let { title ->
        val labels = if (title == R.string.theme_mode) ThemeMode.entries.map { it.label } else AppLanguage.entries.map { it.label }
        val selected = if (title == R.string.theme_mode) mode.label else language.label
        AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(stringResource(title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    labels.forEachIndexed { index, label ->
                        Choice(selected == label, stringResource(label)) {
                            picker = null
                            if (title == R.string.theme_mode) changeTheme(ThemeMode.entries[index])
                            else changeLanguage(AppLanguage.entries[index])
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picker = null }) { Text(stringResource(R.string.cancel)) } },
        )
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

internal fun flavorName(): Int = when (BuildConfig.FLAVOR) {
    "fdroid" -> R.string.flavor_fdroid
    "play" -> R.string.flavor_play
    else -> R.string.flavor_github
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
