// Settings: phone setup checks, GitHub updates (github flavor only) and About.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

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

/** A page with a back arrow (none when [onBack] is null, as on the tab pages), a title and a scrolling column that stays above the keyboard. */
@Composable
fun SubPage(
    title: String,
    onBack: (() -> Unit)?,
    snackbar: SnackbarHostState? = null,
    spacing: Dp = Space.s,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { snackbar?.let { ToastHost(it) } },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                title = { Text(title) },
                actions = actions,
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        if (bottomBar == null) {
            Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
                PageColumn(Modifier, spacing, content)
            }
        } else {
            // A bar pinned under the page, like a chat's message box. It spans the full width down to the bottom
            // edge, and keeps its own controls clear of the gesture bar, the keyboard and cutouts (see [BarInsets]).
            Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), horizontalAlignment = Alignment.CenterHorizontally) {
                PageColumn(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), spacing, content)
                bottomBar()
            }
        }
    }
}

/**
 * What a bar pinned under a [SubPage] keeps its controls clear of: the gesture or button bar, the
 * keyboard (whichever is taller) and, in landscape, cutouts and side bars. Its background may go under them.
 */
val BarInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

@Composable
private fun PageColumn(modifier: Modifier, spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** A small heading above a group of settings rows. */
@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        Modifier.fullBleed().padding(start = Space.l, top = Space.l, bottom = Space.xs).semantics { heading() },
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
    accent: Accent = Accent.ORGANIZE,
    stateDescription: String? = null,
    trailing: @Composable () -> Unit = { if (onClick != null) Chevron() },
) {
    val rowModifier = if (stateDescription == null) {
        Modifier
    } else {
        Modifier.semantics { this.stateDescription = stateDescription }
    }
    RowLayout(
        icon, title, supporting,
        if (onClick != null) rowModifier.clickable(role = Role.Button, onClick = onClick) else rowModifier,
        accent,
        trailing = trailing,
    )
}

@Composable
private fun RowLayout(
    icon: ImageVector,
    title: String,
    supporting: String?,
    modifier: Modifier = Modifier,
    accent: Accent,
    horizontalPadding: Dp = Space.l,
    leading: @Composable () -> Unit = { AccentIcon(icon, accent) },
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = UiSize.listRowMinHeight).padding(horizontal = horizontalPadding, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            supporting?.let {
                Text(
                    it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

/** A row whose switch is the whole row, so the target is large and TalkBack reads one control. */
@Composable
fun SwitchRow(
    icon: ImageVector,
    title: String,
    supporting: String?,
    checked: Boolean,
    enabled: Boolean = true,
    horizontalPadding: Dp = Space.l,
    leading: @Composable () -> Unit = { AccentIcon(icon, Accent.ACTION) },
    onChange: (Boolean) -> Unit,
) {
    RowLayout(
        icon, title, supporting, Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        accent = Accent.ACTION, horizontalPadding = horizontalPadding, leading = leading,
    ) {
        ChatSwitch(checked, enabled = enabled)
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

@Composable
private fun AppearanceRows(mode: ThemeMode, changeTheme: (ThemeMode) -> Unit, changeLanguage: (AppLanguage) -> Unit) {
    val language = AppLanguage.current(LocalContext.current)
    var picking by rememberSaveable { mutableStateOf(false) }
    SectionHeader(stringResource(R.string.appearance))
    RowGroup(
        listOf(
            { ThemeRow(mode, changeTheme) },
            {
                SettingRow(
                    Icons.Outlined.Language, stringResource(R.string.app_language), stringResource(language.label),
                    onClick = { picking = true },
                )
            },
            {
                val prefs = AppPrefs(LocalContext.current)
                LaunchedEffect(Unit) { DoodleSetting.on = prefs.doodle }
                SwitchRow(Icons.Outlined.Palette, stringResource(R.string.doodle_setting), stringResource(R.string.doodle_setting_info), DoodleSetting.on) {
                    prefs.doodle = it
                    DoodleSetting.on = it
                }
            },
        ),
    )
    if (picking) {
        ChatDialog(
            onDismissRequest = { picking = false },
            icon = { Icon(Icons.Outlined.Language, contentDescription = null) },
            title = { Text(stringResource(R.string.app_language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    AppLanguage.entries.forEach { option ->
                        Choice(option == language, stringResource(option.label)) {
                            picking = false
                            changeLanguage(option)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Three options are few enough to pick in place, with an icon each, instead of in a dialog. */
@Composable
private fun ThemeRow(mode: ThemeMode, changeTheme: (ThemeMode) -> Unit) {
    // Same shape as the Only/Never chat lists: the current choice in the row, the options open in place.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expandState = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = UiSize.listRowMinHeight)
            .clickable(role = Role.Button, onClick = { expanded = !expanded })
            .semantics { stateDescription = expandState }
            .padding(horizontal = Space.l, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccentIcon(Icons.Outlined.Palette, Accent.ORGANIZE)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(mode.label))
        }
        DisclosureIcon(expanded)
    }
    if (!expanded) return
    // Each choice spans the whole card, edge to edge; the card's own shape rounds it where needed.
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        ThemeMode.entries.forEach { option ->
            val chosen = option == mode
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = UiSize.listRowMinHeight)
                    .selectable(selected = chosen, role = Role.RadioButton) { changeTheme(option) }
                    .padding(horizontal = Space.l, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                // Same width as the palette icon above, so icons and labels line up with the row's title.
                Box(Modifier.size(UiSize.listIconSize), contentAlignment = Alignment.Center) {
                    Icon(option.icon, contentDescription = null, tint = tint)
                }
                Text(
                    stringResource(option.label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                )
                if (chosen) Icon(Icons.Filled.Check, contentDescription = null, tint = tint)
            }
        }
    }
}

private val ThemeMode.icon: ImageVector
    get() = when (this) {
        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.DARK -> Icons.Outlined.DarkMode
    }

/** The GitHub check row and the two independent update choices. */
@Composable
private fun UpdateRows() {
    val context = LocalContext.current
    val prefs = remember { UpdatePrefs(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var autoCheck by remember { mutableStateOf(prefs.autoUpdate) }
    var autoDownload by remember { mutableStateOf(prefs.autoDownloadUpdates) }
    val version = ltr(Updates.release?.version?.toString().orEmpty())
    val installed = ltr(BuildConfig.VERSION_NAME)
    val rows: List<@Composable () -> Unit> = listOf(
        {
            val busy = Updates.busy
            SettingRow(
                Icons.Outlined.SystemUpdate,
                stringResource(R.string.check_updates),
                when (Updates.status) {
                    Updates.Status.IDLE -> stringResource(R.string.update_installed_version, installed)

                    Updates.Status.CHECKING -> stringResource(R.string.update_checking)

                    Updates.Status.UP_TO_DATE -> stringResource(R.string.update_current_version, installed)

                    Updates.Status.AVAILABLE -> stringResource(
                        if (Updates.canInstall) R.string.update_available else R.string.update_debug,
                        version,
                    )

                    Updates.Status.DOWNLOADING -> stringResource(R.string.update_downloading, version)

                    Updates.Status.READY -> stringResource(R.string.update_ready, version)

                    Updates.Status.FAILED -> stringResource(R.string.update_failed)

                    Updates.Status.DOWNLOAD_FAILED -> stringResource(R.string.update_download_failed)

                    Updates.Status.INSTALL_FAILED -> stringResource(R.string.update_install_failed)
                },
                onClick = if (busy) {
                    null
                } else {
                    {
                        if (Updates.canInstall && Updates.release != null && Updates.status != Updates.Status.FAILED) {
                            Updates.showPrompt()
                        } else {
                            scope.launch { if (Updates.check(prefs)) Updates.showPrompt() }
                        }
                    }
                },
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(UiSize.iconL), strokeWidth = UiSize.progressStroke) else Chevron()
            }
        },
        {
            SwitchRow(Icons.Outlined.Update, stringResource(R.string.auto_update), stringResource(R.string.auto_update_info), autoCheck) {
                autoCheck = it
                prefs.autoUpdate = it
            }
        },
        {
            SwitchRow(
                Icons.Outlined.SystemUpdate,
                stringResource(R.string.auto_download_updates),
                stringResource(R.string.auto_download_updates_info),
                checked = autoCheck && autoDownload,
                enabled = autoCheck,
            ) {
                autoDownload = it
                prefs.autoDownloadUpdates = it
            }
        },
    )
    RowGroup(if (Updates.canInstall) rows else rows.take(1))
}

/** One tap downloads, verifies and passes the update to Android for confirmation. */
@Composable
fun UpdateDialog() {
    val release = Updates.release ?: return
    if (!Updates.promptVisible) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val prefs = remember { UpdatePrefs(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val ready = Updates.status == Updates.Status.READY || Updates.status == Updates.Status.INSTALL_FAILED
    ChatDialog(
        onDismissRequest = { if (!Updates.busy) Updates.hidePrompt() },
        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(stringResource(R.string.update_title, ltr(release.version.toString())), textAlign = TextAlign.Center)
                Text(
                    stringResource(R.string.update_installed_version, ltr(BuildConfig.VERSION_NAME)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
                if (release.notes.isNotEmpty()) WhatsNew(release.notes)
                UpdateProgress()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !Updates.busy,
                onClick = { scope.launch { Updates.downloadAndInstall(context, lifecycle, prefs) } },
            ) { Text(stringResource(if (ready) R.string.update_install else R.string.update_now)) }
        },
        dismissButton = {
            TextButton(enabled = !Updates.busy, onClick = Updates::hidePrompt) { Text(stringResource(R.string.later)) }
        },
    )
}

/** The release notes on a tonal card that scrolls on its own, so long notes keep the buttons in view. */
@Composable
private fun WhatsNew(notes: List<ReleaseNote>) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(
            stringResource(R.string.update_whats_new),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()).padding(Space.m),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                notes.forEachIndexed { index, note ->
                    when (note.kind) {
                        ReleaseNote.Kind.HEADING -> Text(
                            note.text,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(top = if (index > 0) Space.xs else 0.dp).semantics { heading() },
                        )

                        ReleaseNote.Kind.BULLET -> Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text(note.text, style = MaterialTheme.typography.bodyMedium)
                        }

                        ReleaseNote.Kind.TEXT -> Text(note.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** What the update is doing now: a short note before it starts, a progress bar, or what went wrong. */
@Composable
private fun UpdateProgress() {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (Updates.status) {
        Updates.Status.DOWNLOADING -> Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            val percent = Updates.progress
            Text(
                if (percent == null) {
                    stringResource(R.string.update_downloading, ltr(Updates.release?.version?.toString().orEmpty()))
                } else {
                    stringResource(R.string.update_downloading_percent, percent)
                },
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            if (percent == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
        }

        Updates.Status.DOWNLOAD_FAILED, Updates.Status.INSTALL_FAILED -> Text(
            stringResource(
                if (Updates.status == Updates.Status.DOWNLOAD_FAILED) R.string.update_download_failed else R.string.update_install_failed,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )

        Updates.Status.READY -> Text(stringResource(R.string.update_install_confirmation), style = MaterialTheme.typography.bodySmall, color = muted)

        else -> Text(stringResource(R.string.update_one_tap_info), style = MaterialTheme.typography.bodySmall, color = muted)
    }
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
