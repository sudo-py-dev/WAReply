// Formats bounded diagnostics without reading exception messages or application data.
package com.wareply.app.crash

import java.util.Collections
import java.util.IdentityHashMap

internal const val MAX_REPORT_CHARS = 12 * 1024

internal fun formatCrash(version: String, api: Int, mainThread: Boolean, error: Throwable): String {
    val seen = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    return buildString {
        appendLine("WAReply ${version.take(120)}")
        appendLine("Android API $api")
        appendLine(if (mainThread) "Thread: main" else "Thread: background")
        appendLine()
        var cause: Throwable? = error
        while (cause != null && seen.size < 5 && seen.add(cause) && length < MAX_REPORT_CHARS) {
            if (cause !== error) append("Caused by: ")
            appendLine(cause.javaClass.name.take(200))
            val frames = cause.stackTrace
            for (index in 0 until minOf(frames.size, 30)) {
                if (length >= MAX_REPORT_CHARS) break
                val frame = frames[index]
                appendLine("  at ${frame.className.take(200)}.${frame.methodName.take(100)}:${frame.lineNumber}")
            }
            if (frames.size > 30) appendLine("  … more frames")
            cause = cause.cause
        }
        if (cause != null) appendLine("… more causes")
    }.take(MAX_REPORT_CHARS)
}
