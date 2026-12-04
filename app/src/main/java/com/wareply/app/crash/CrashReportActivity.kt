// Standalone report preview, usable even when the normal app cannot start.
package com.wareply.app.crash

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.wareply.app.MainActivity
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.withAppLanguage
import com.wareply.app.ui.SubPage
import com.wareply.app.ui.theme.AppTheme
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.Space
import com.wareply.app.update.GitHubUpdates
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CrashReportActivity : ComponentActivity() {
    private var report by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(true)
    private var readFailed by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.withAppLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val mode = AppPrefs(this).themeMode
        setContent { AppTheme(mode) { ReportScreen() } }
        lifecycleScope.launch {
            try {
                report = withContext(Dispatchers.IO) {
                    CrashGuard.read(this@CrashReportActivity)
                }
            } catch (_: IOException) {
                readFailed = true
            }
            loading = false
        }
    }

    @Composable
    private fun ReportScreen() {
        val scope = rememberCoroutineScope()
        var feedback by rememberSaveable { mutableStateOf<Int?>(null) }
        var confirmClear by rememberSaveable { mutableStateOf(false) }
        var clearing by remember { mutableStateOf(false) }
        val text = report
        SubPage(stringResource(R.string.crash_reports), ::finish) {
            when {
                loading -> CircularProgressIndicator()
                readFailed -> Text(stringResource(R.string.crash_read_failed))
                text == null -> Text(stringResource(R.string.crash_empty))
                else -> {
                    Text(stringResource(R.string.crash_instructions))
                    Button(
                        shape = MaterialTheme.shapes.small,
                        contentPadding = UiSize.buttonPadding,
                        onClick = { feedback = copyReport(text) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.crash_copy))
                    }
                    FilledTonalButton(
                        shape = MaterialTheme.shapes.small,
                        contentPadding = UiSize.buttonPadding,
                        onClick = { feedback = openIssue() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.crash_open_github))
                    }
                }
            }
            feedback?.let {
                Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (intent.getBooleanExtra(RECOVERY, false)) {
                TextButton(onClick = ::continueToApp, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.crash_continue))
                }
            }
            if (text != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    SelectionContainer {
                        Text(
                            text,
                            Modifier.padding(Space.l),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                textDirection = TextDirection.Ltr,
                            ),
                        )
                    }
                }
            }
            if (text != null || readFailed) {
                TextButton(onClick = { confirmClear = true }, enabled = !clearing) {
                    Text(stringResource(R.string.crash_clear))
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
                            if (withContext(Dispatchers.IO) { CrashGuard.clear(this@CrashReportActivity) }) {
                                report = null
                                readFailed = false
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

    private fun copyReport(text: String): Int {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return R.string.crash_copy_failed
        return try {
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.crash_reports), text))
            R.string.crash_copied
        } catch (_: SecurityException) {
            R.string.crash_copy_failed
        }
    }

    private fun openIssue(): Int? {
        val url = "https://github.com/${GitHubUpdates.REPO}/issues/new"
        return try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
            null
        } catch (_: ActivityNotFoundException) {
            R.string.crash_browser_failed
        } catch (_: SecurityException) {
            R.string.crash_browser_failed
        }
    }

    private fun continueToApp() {
        startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.SKIP_CRASH_REPORT, true))
        finish()
    }

    companion object {
        private const val RECOVERY = "recovery"

        internal fun intent(context: Context, recovery: Boolean = false): Intent =
            Intent(context, CrashReportActivity::class.java).putExtra(RECOVERY, recovery)
    }
}
