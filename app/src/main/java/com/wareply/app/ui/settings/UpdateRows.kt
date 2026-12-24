// Settings, Updates: check, download and what's new. Only for builds that update themselves.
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
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.Chevron
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.components.ltr
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.ReleaseNote
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.update.Updates
import kotlinx.coroutines.launch

/** The GitHub check row and the two independent update choices. */
@Composable
internal fun UpdateRows() {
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
