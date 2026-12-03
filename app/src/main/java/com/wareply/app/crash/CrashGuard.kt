// Records the latest uncaught failure and lets Android terminate the failed process.
package com.wareply.app.crash

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Looper
import android.os.Process
import android.util.AtomicFile
import com.wareply.app.BuildConfig
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

class WAReplyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // The report viewer has its own process so it can open even after a startup crash.
        if (getProcessName() == packageName) CrashGuard.install(this)
    }
}

internal object CrashGuard {
    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val recording = AtomicBoolean()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Let the first crashing thread finish writing before the process is terminated.
            if (recording.compareAndSet(false, true)) {
                try {
                    val report = formatCrash(
                        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) ${BuildConfig.FLAVOR} ${BuildConfig.BUILD_TYPE}",
                        Build.VERSION.SDK_INT,
                        thread == Looper.getMainLooper().thread,
                        error,
                    )
                    val file = file(context)
                    val stream = file.startWrite()
                    try {
                        stream.write(report.toByteArray(Charsets.UTF_8))
                        file.finishWrite(stream)
                    } catch (failure: Throwable) {
                        file.failWrite(stream)
                        throw failure
                    }
                } catch (_: Throwable) {
                    // Even a failure to save must reach Android's normal crash handler.
                } finally {
                    previous?.uncaughtException(thread, error)
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            }
        }
    }

    fun hasReport(context: Context): Boolean = file(context).baseFile.isFile

    @Throws(IOException::class)
    fun read(context: Context): String? {
        if (!hasReport(context)) return null
        return file(context).baseFile.bufferedReader().use { reader ->
            val buffer = CharArray(MAX_REPORT_CHARS)
            val size = reader.readNCharsCompat(buffer)
            String(buffer, 0, size).takeIf { it.isNotBlank() }
        }
    }

    fun clear(context: Context): Boolean {
        val report = file(context).baseFile
        return report.delete() || !report.exists()
    }

    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "last-crash.txt"))

    private fun java.io.Reader.readNCharsCompat(buffer: CharArray): Int {
        var size = 0
        while (size < buffer.size) {
            val count = read(buffer, size, buffer.size - size)
            if (count < 0) break
            size += count
        }
        return size
    }
}
