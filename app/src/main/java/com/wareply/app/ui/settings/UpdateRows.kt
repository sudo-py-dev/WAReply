// Settings, Updates: check and download. Only for builds that update themselves.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.ui.components.Chevron
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.components.ltr
import com.wareply.app.ui.theme.UiSize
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

internal fun flavorName(): Int = when (BuildConfig.FLAVOR) {
    "fdroid" -> R.string.flavor_fdroid
    "play" -> R.string.flavor_play
    else -> R.string.flavor_github
}
