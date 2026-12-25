// The dialog that offers a new version, with what's new and the download progress.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.ltr
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.ReleaseNote
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.update.Updates
import kotlinx.coroutines.launch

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
                Modifier.fillMaxWidth().heightIn(max = UiSize.notesMaxHeight).verticalScroll(rememberScrollState()).padding(Space.m),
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
