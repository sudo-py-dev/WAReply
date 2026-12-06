// Keeps the CPU running while a reply waits. Handler delays count uptime, which stops while the phone
// sleeps, so without this a reply set to wait a minute could go out many minutes later.
package com.wareply.app.service

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock

/** When the awake window has to end. Pure, so the timing is tested without a phone. */
internal object AwakeWindow {
    /** Time added after the last due reply, so it is sent before the CPU may sleep again. */
    const val MARGIN_MS = 15_000L

    /** No reply waits longer than this: the longest delay is 300 seconds, before each part of a reply. */
    const val MAX_MS = 10 * 60_000L

    /**
     * The new end of the window when [waitMillis] from [now] reaches past [currentEnd], or null when the
     * current window already covers it. A wake lock with a timeout takes the newest timeout, so it is only
     * ever renewed to reach further.
     */
    fun extend(currentEnd: Long, now: Long, waitMillis: Long): Long? {
        if (waitMillis <= 0L) return null
        val end = now + waitMillis.coerceAtMost(MAX_MS) + MARGIN_MS
        return end.takeIf { it > currentEnd }
    }
}

internal object StayAwake {
    private const val TAG = "WAReply:waiting-reply"
    private val lock = Any()
    private var wakeLock: PowerManager.WakeLock? = null
    private var end = 0L

    /** Keeps the CPU running for at least [waitMillis] more. It lets go by itself when the time is up. */
    fun forAtLeast(context: Context, waitMillis: Long) = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        val next = AwakeWindow.extend(end, now, waitMillis) ?: return@synchronized
        val wake = wakeLock ?: context.applicationContext.getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)
            ?.apply { setReferenceCounted(false) }
            ?.also { wakeLock = it }
            ?: return@synchronized
        try {
            wake.acquire(next - now)
            end = next
        } catch (_: RuntimeException) {
            // Without the lock the reply still goes out, only perhaps late, as before.
        }
    }

    /** Lets the CPU sleep now, when nothing is waiting any more (the listener disconnected). */
    fun release() = synchronized(lock) {
        try {
            wakeLock?.takeIf { it.isHeld }?.release()
        } catch (_: RuntimeException) {
            // Already released by its timeout.
        }
        end = 0L
    }
}
