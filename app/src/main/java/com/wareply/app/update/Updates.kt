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
import com.wareply.app.AppPrefs
import com.wareply.app.BuildConfig
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException

internal object Updates {
    enum class Status { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED }

    /** False in the fdroid and play flavors, which have no internet access. */
    val enabled: Boolean = BuildConfig.IN_APP_UPDATES

    /** Debug builds are signed with another key, so they can check but never install. */
    val canInstall: Boolean = enabled && !BuildConfig.DEBUG

    val installed: Version? = Version.parse(BuildConfig.VERSION_NAME)

    var status by mutableStateOf(Status.IDLE)
        private set
    var release by mutableStateOf<Release?>(null)
        private set
    var apk by mutableStateOf<File?>(null)
        private set
    var promptVisible by mutableStateOf(false)
        private set

    fun hidePrompt() {
        promptVisible = false
    }

    fun showPrompt() {
        if (release != null && canInstall) promptVisible = true
    }

    /**
     * The automatic check: release builds, when the person left it on. See [UpdateSchedule] for
     * when it runs. The dialog opens once per version; the home banner stays until installed.
     */
    suspend fun checkIfDue(prefs: AppPrefs) {
        if (!canInstall || !prefs.autoUpdate) return
        if (!UpdateSchedule.due(System.currentTimeMillis(), prefs.lastUpdateCheck, status)) return
        if (!check(prefs)) return
        val found = release?.version
        if (UpdateSchedule.shouldPrompt(found, Version.parse(prefs.updatePrompted))) {
            prefs.updatePrompted = found.toString()
            showPrompt()
        }
    }

    /** Asks GitHub for a newer version. Returns false when the check failed. */
    suspend fun check(prefs: AppPrefs): Boolean {
        val version = installed
        if (!enabled || version == null || status == Status.CHECKING || status == Status.DOWNLOADING) return false
        val previous = status
        status = Status.CHECKING
        return try {
            val found = GitHubUpdates.newest(version)
            prefs.lastUpdateCheck = System.currentTimeMillis()
            release = found
            status = if (found != null) Status.AVAILABLE else Status.UP_TO_DATE
            true
        } catch (error: CancellationException) {
            status = previous
            throw error
        } catch (_: IOException) {
            status = Status.FAILED
            false
        } catch (_: SecurityException) {
            status = Status.FAILED
            false
        }
    }

    suspend fun download(context: Context) {
        val update = release ?: return
        if (!canInstall || status == Status.DOWNLOADING) return
        status = Status.DOWNLOADING
        try {
            apk = GitHubUpdates.download(context.applicationContext, update)
            status = Status.READY
        } catch (error: CancellationException) {
            status = Status.AVAILABLE
            throw error
        } catch (_: IOException) {
            status = Status.FAILED
        } catch (_: SecurityException) {
            status = Status.FAILED
        }
    }

    /** Hands the verified APK to the system installer, after the person allows installs from WAReply. */
    fun install(context: Context) {
        val file = apk?.takeIf { it.isFile } ?: return
        try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                return
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, APK_TYPE)
            // Only the system installer gets the file, never another app that claims APKs.
            val installer = systemInstaller(context.packageManager, intent) ?: throw ActivityNotFoundException()
            intent.setClassName(installer.first, installer.second)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            hidePrompt()
        } catch (_: ActivityNotFoundException) {
            status = Status.FAILED
        } catch (_: IllegalArgumentException) {
            status = Status.FAILED
        } catch (_: SecurityException) {
            status = Status.FAILED
        }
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
