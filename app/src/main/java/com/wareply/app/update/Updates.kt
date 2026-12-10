// Update state shared by the launch check, the update dialog and Settings, plus the install step.
package com.wareply.app.update

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import com.wareply.app.AppPrefs
import com.wareply.app.BuildConfig
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException

internal object Updates {
    enum class Status { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED, DOWNLOAD_FAILED, INSTALL_FAILED }

    /** False in the fdroid and play flavors, which have no internet access. */
    val enabled: Boolean = BuildConfig.IN_APP_UPDATES

    /** Debug builds are signed with another key, so they can check but never install. */
    val canInstall: Boolean = enabled && !BuildConfig.DEBUG

    val installed: Version? = Version.parse(BuildConfig.VERSION_NAME)

    var status by mutableStateOf(Status.IDLE)
        private set
    var release by mutableStateOf<Release?>(null)
        private set

    /** Percent downloaded, or null while the size is unknown. */
    var progress by mutableStateOf<Int?>(null)
        private set
    private var apk: File? = null
    private var returningFromInstallSettings = false

    val busy: Boolean
        get() = status == Status.CHECKING || status == Status.DOWNLOADING
    var promptVisible by mutableStateOf(false)
        private set

    fun hidePrompt() {
        promptVisible = false
    }

    fun showPrompt() {
        if (release != null && canInstall) promptVisible = true
    }

    /** Called only while the activity is resumed. No background installer launches. */
    suspend fun onForeground(context: Context, prefs: AppPrefs, lifecycle: Lifecycle) {
        if (!canInstall) return
        if (returningFromInstallSettings) {
            returningFromInstallSettings = false
            if (context.packageManager.canRequestPackageInstalls()) install(context)
            return
        }
        if (!prefs.autoUpdate) return
        if (UpdateSchedule.due(System.currentTimeMillis(), prefs.lastUpdateCheck, status)) check(prefs)
        val found = release?.version ?: return
        if (status != Status.AVAILABLE) return
        if (UpdateSchedule.shouldAutoDownload(found, prefs.autoDownloadUpdates, Version.parse(prefs.updateAutoAttempted))) {
            showPrompt()
            download(context)
            // A cancelled download can resume on the next foreground visit. A failure is manual retry only.
            prefs.updateAutoAttempted = found.toString()
            prefs.updatePrompted = found.toString()
            if (prefs.autoUpdate && prefs.autoDownloadUpdates && status == Status.READY &&
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            ) {
                install(context, requestPermission = false)
            }
        } else if (UpdateSchedule.shouldPrompt(found, Version.parse(prefs.updatePrompted))) {
            prefs.updatePrompted = found.toString()
            showPrompt()
        }
    }

    /** Asks GitHub for a newer version. Returns false when the check failed. */
    suspend fun check(prefs: AppPrefs): Boolean {
        val version = installed
        if (!enabled || version == null || busy) return false
        val previous = status
        status = Status.CHECKING
        val attemptedAt = System.currentTimeMillis()
        return try {
            val found = GitHubUpdates.newest(version)
            prefs.lastUpdateCheck = attemptedAt
            if (release != found) apk = null
            release = found
            status = when {
                found == null -> Status.UP_TO_DATE
                apk?.isFile == true -> Status.READY
                else -> Status.AVAILABLE
            }
            true
        } catch (error: CancellationException) {
            status = previous
            throw error
        } catch (_: IOException) {
            prefs.lastUpdateCheck = attemptedAt
            status = Status.FAILED
            false
        } catch (_: SecurityException) {
            prefs.lastUpdateCheck = attemptedAt
            status = Status.FAILED
            false
        }
    }

    /** A manual tap downloads if needed, then opens Android's confirmation when still in front. */
    suspend fun downloadAndInstall(context: Context, lifecycle: Lifecycle, prefs: AppPrefs) {
        if (!canInstall || busy) return
        if (apk?.isFile != true) download(context)
        if (status == Status.READY || status == Status.INSTALL_FAILED) {
            // A later foreground check should not re-open the installer after this manual attempt.
            prefs.updateAutoAttempted = release?.version?.toString().orEmpty()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) install(context)
        }
    }

    private suspend fun download(context: Context) {
        val update = release ?: return
        if (!canInstall || busy) return
        apk = null
        progress = null
        status = Status.DOWNLOADING
        try {
            apk = GitHubUpdates.download(context.applicationContext, update) { progress = it }
            status = Status.READY
        } catch (error: CancellationException) {
            status = Status.AVAILABLE
            throw error
        } catch (_: IOException) {
            status = Status.DOWNLOAD_FAILED
        } catch (_: SecurityException) {
            status = Status.DOWNLOAD_FAILED
        }
    }

    /** Only Android's system installer receives the verified APK. Android still asks for consent. */
    private fun install(context: Context, requestPermission: Boolean = true) {
        if (!canInstall || busy) return
        val file = apk?.takeIf { it.isFile }
        if (file == null) {
            apk = null
            status = Status.DOWNLOAD_FAILED
            return
        }
        try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                status = Status.READY
                if (requestPermission) {
                    returningFromInstallSettings = true
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                return
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, APK_TYPE)
            val installer = systemInstaller(context.packageManager, intent) ?: throw ActivityNotFoundException()
            intent.setClassName(installer.first, installer.second)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            status = Status.READY
            hidePrompt()
        } catch (_: ActivityNotFoundException) {
            installFailed()
        } catch (_: IllegalArgumentException) {
            installFailed()
        } catch (_: SecurityException) {
            installFailed()
        }
    }

    private fun installFailed() {
        returningFromInstallSettings = false
        status = Status.INSTALL_FAILED
    }

    // Only the github flavor installs updates, and its manifest declares the matching <queries>.
    @SuppressLint("QueryPermissionsNeeded")
    private fun systemInstaller(packages: PackageManager, intent: Intent): Pair<String, String>? {
        val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
        val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packages.queryIntentActivities(intent, flags)
        }
        return matches.firstOrNull { it.activityInfo.exported }?.activityInfo?.let { it.packageName to it.name }
    }

    private const val APK_TYPE = "application/vnd.android.package-archive"
}
