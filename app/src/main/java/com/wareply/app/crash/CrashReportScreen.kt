// Shows the same local report in Settings and in the standalone recovery activity.
package com.wareply.app.crash

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.core.net.toUri
import com.wareply.app.R
import com.wareply.app.ui.CardSurface
import com.wareply.app.ui.EmptyNote
import com.wareply.app.ui.Hint
import com.wareply.app.ui.SectionCard
import com.wareply.app.ui.SubPage
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.GitHubUpdates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private sealed interface ReportState {
    data object Loading : ReportState
    data object Empty : ReportState
    data object ReadFailed : ReportState
    data class Saved(val text: String) : ReportState
}

@Composable
internal fun CrashReportScreen(onBack: () -> Unit, onContinue: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<ReportState>(ReportState.Loading) }
    var readAttempt by remember { mutableIntStateOf(0) }
    var feedback by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    val actionSize = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget)

    LaunchedEffect(readAttempt) {
        report = withContext(Dispatchers.IO) {
            try {
                CrashGuard.read(context)?.let { ReportState.Saved(it) } ?: ReportState.Empty
            } catch (_: IOException) {
                ReportState.ReadFailed
            }
        }
    }

    SubPage(stringResource(R.string.crash_reports), onBack, spacing = Space.m) {
        if (onContinue != null) {
            Button(
                onClick = onContinue,
                modifier = Modifier.padding(horizontal = Space.m).then(actionSize),
                contentPadding = UiSize.buttonPadding,
            ) { Text(stringResource(R.string.crash_continue), textAlign = TextAlign.Center) }
        }
        when (val current = report) {
            ReportState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())

            ReportState.Empty -> CardSurface {
                EmptyNote(Icons.Outlined.BugReport, stringResource(R.string.crash_empty), Modifier.padding(Space.m))
            }

            ReportState.ReadFailed -> SectionCard(stringResource(R.string.crash_read_failed)) {
                OutlinedButton(
                    enabled = !clearing,
                    onClick = {
                        feedback = null
                        report = ReportState.Loading
                        readAttempt++
                    },
                    modifier = actionSize,
                    contentPadding = UiSize.buttonPadding,
                ) { Text(stringResource(R.string.check_again), textAlign = TextAlign.Center) }
                TextButton(
                    onClick = { confirmClear = true },
                    modifier = actionSize,
                    enabled = !clearing,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.crash_clear), textAlign = TextAlign.Center)
                }
            }

            is ReportState.Saved -> {
                SectionCard(stringResource(R.string.crash_saved_title)) {
                    Hint(stringResource(R.string.crash_instructions))
                    Button(
                        onClick = { feedback = copyReport(context, current.text) },
                        modifier = actionSize,
                        colors = if (onContinue == null) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                        contentPadding = UiSize.buttonPadding,
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Text(stringResource(R.string.crash_copy), Modifier.padding(start = ButtonDefaults.IconSpacing), textAlign = TextAlign.Center)
                    }
                    OutlinedButton(
                        onClick = { feedback = openIssue(context) },
                        modifier = actionSize,
                        contentPadding = UiSize.buttonPadding,
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Text(
                            stringResource(R.string.crash_open_github),
                            Modifier.padding(start = ButtonDefaults.IconSpacing),
                            textAlign = TextAlign.Center,
                        )
                    }
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = actionSize,
                        enabled = !clearing,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(stringResource(R.string.crash_clear), textAlign = TextAlign.Center)
                    }
                }
            }
        }
        feedback?.let {
            Text(
                stringResource(it),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = Space.m),
                style = MaterialTheme.typography.bodyMedium,
                color = if (it == R.string.crash_copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        (report as? ReportState.Saved)?.let { saved ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                SelectionContainer {
                    Text(
                        saved.text,
                        Modifier.padding(Space.l),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            textDirection = TextDirection.Ltr,
                        ),
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.crash_clear)) },
            text = { Text(stringResource(R.string.crash_clear_info)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    clearing = true
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) { CrashGuard.clear(context) }
                        if (deleted) {
                            report = ReportState.Empty
                            feedback = null
                        } else {
                            feedback = R.string.crash_clear_failed
                        }
                        clearing = false
                    }
                }) { Text(stringResource(R.string.crash_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private fun copyReport(context: Context, text: String): Int {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return R.string.crash_copy_failed
    return try {
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.crash_reports), text))
        R.string.crash_copied
    } catch (_: SecurityException) {
        R.string.crash_copy_failed
    }
}

private fun openIssue(context: Context): Int? {
    val url = "https://github.com/${GitHubUpdates.REPO}/issues/new"
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
        null
    } catch (_: ActivityNotFoundException) {
        R.string.crash_browser_failed
    } catch (_: SecurityException) {
        R.string.crash_browser_failed
    }
}
