// Verifies the public diagnostics exclude runtime data and stay bounded.
package com.wareply.app.crash

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReportTest {
    @Test
    fun reportKeepsCodeLocationsAndOmitsMessagesAndFileNames() {
        val cause = IllegalArgumentException("private WhatsApp message")
        cause.stackTrace = arrayOf(StackTraceElement("com.wareply.Replies", "send", "/private/path", 12))
        val error = IllegalStateException("private chat name", cause)

        val report = formatCrash("1.0 github", 37, false, error)

        assertTrue(report.contains("WAReply 1.0 github\nAndroid API 37\nThread: background"))
        assertTrue(report.contains("Caused by: java.lang.IllegalArgumentException"))
        assertTrue(report.contains("com.wareply.Replies.send:12"))
        assertFalse(report.contains("private"))
    }

    @Test
    fun reportBoundsFramesAndHandlesCyclicCauses() {
        val first = IllegalStateException()
        val second = IllegalArgumentException(first)
        first.initCause(second)
        val frame = StackTraceElement("a".repeat(500), "b".repeat(500), "test", 1)
        first.stackTrace = Array(100) { frame }
        second.stackTrace = Array(100) { frame }

        val report = formatCrash("1.0", 37, true, first)

        assertTrue(report.length <= MAX_REPORT_CHARS)
        assertTrue(report.contains("more frames"))
        assertTrue(report.contains("Thread: main"))
    }
}
