// Checks GitHub releases for a newer WAReply and downloads the APK after verifying its checksum.
// Only the github flavor has the INTERNET permission; the other flavors never call this.
package com.wareply.app.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.wareply.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal object GitHubUpdates {
    const val REPO = "sudo-py-dev/WAReply"
    private const val MAX_APK_BYTES = 100L * 1024 * 1024
    private const val MAX_LIST_BYTES = 2 * 1024 * 1024

    // Release downloads redirect to GitHub's asset hosts; nothing else is ever contacted.
    private val allowedHosts = setOf(
        "api.github.com",
        "github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
    )

    suspend fun newest(installed: Version): Release? = withContext(Dispatchers.IO) {
        val body = response("https://api.github.com/repos/$REPO/releases?per_page=20") { input, _ ->
            input.readBoundedText(MAX_LIST_BYTES)
        }
        Releases.newest(body, installed)
    }

    private fun downloadUrl(release: Release, file: String) =
        "https://github.com/$REPO/releases/download/${release.tag}/$file"

    /** [onProgress] gets whole percents as they change, or null while the size is unknown. */
    suspend fun download(context: Context, release: Release, onProgress: (Int?) -> Unit): File = withContext(Dispatchers.IO) {
        val line = response(downloadUrl(release, "${release.apkName}.sha256")) { input, _ -> input.readBoundedText(1024) }
        val expected = Releases.checksum(line, release.apkName) ?: throw IOException("Invalid release checksum")

        val directory = File(context.cacheDir, "updates")
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create update cache")
        val temporary = File.createTempFile("update-", ".apk", directory)
        val job = currentCoroutineContext()
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            response(downloadUrl(release, release.apkName)) { input, size ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    var shown = Releases.percent(0, size)
                    onProgress(shown)
                    while (true) {
                        job.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_APK_BYTES) throw IOException("APK exceeds download limit")
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        val percent = Releases.percent(total, size)
                        if (percent != shown) {
                            shown = percent
                            onProgress(percent)
                        }
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != expected) throw IOException("APK checksum mismatch")
            // Android also refuses an APK signed with another key; this catches a wrong file early.
            val archive = context.packageManager.archiveInfo(temporary.path) ?: throw IOException("Invalid APK")
            if (archive.packageName != context.packageName ||
                archive.versionName != release.version.toString() ||
                PackageInfoCompat.getLongVersionCode(archive) <= BuildConfig.VERSION_CODE
            ) {
                throw IOException("APK does not update this installation")
            }
            val verified = File(directory, release.apkName)
            if (!temporary.renameTo(verified)) throw IOException("Cannot save verified APK")
            directory.listFiles()?.filter { it != verified }?.forEach { it.delete() }
            verified
        } finally {
            temporary.delete()
        }
    }

    /** [consume] gets the body and its announced length, or -1 when the server sends none. */
    private fun <T> response(address: String, consume: (InputStream, Long) -> T): T {
        var url = URL(address)
        repeat(5) {
            if (url.protocol != "https" || url.host !in allowedHosts) throw IOException("Unexpected update host")
            val connection = url.openConnection() as? HttpsURLConnection ?: throw IOException("Not an HTTPS connection")
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                when (val status = connection.responseCode) {
                    200 -> return connection.inputStream.use { consume(it, connection.contentLengthLong) }

                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location") ?: throw IOException("Missing redirect")
                        url = URL(url, location)
                    }

                    else -> throw IOException("GitHub returned HTTP $status")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many update redirects")
    }

    private fun InputStream.readBoundedText(limit: Int): String {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = read(buffer)
            if (count < 0) return bytes.toString(Charsets.UTF_8.name())
            if (bytes.size() + count > limit) throw IOException("Update response exceeds limit")
            bytes.write(buffer, 0, count)
        }
    }

    // Android 13 replaced the int-flag method with a typed one that older versions lack.
    private fun PackageManager.archiveInfo(path: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            getPackageArchiveInfo(path, 0)
        }
}
