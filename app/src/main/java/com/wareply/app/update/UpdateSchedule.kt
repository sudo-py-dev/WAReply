// When the automatic update check runs, kept apart from Updates so it can be tested on its own.
package com.wareply.app.update

internal object UpdateSchedule {
    /** GitHub allows 60 anonymous requests an hour; one check an hour stays far below that. */
    const val MIN_GAP_MS = 60 * 60 * 1000L

    /**
     * Whether to check now. A fresh start (IDLE) always checks, since a found update is kept only in
     * memory and the home banner would otherwise vanish after a restart. After that it checks each
     * time WAReply comes to the front, at most once an hour, also after a check that found nothing
     * or failed. A clock set back counts as due.
     */
    fun due(now: Long, lastCheck: Long, status: Updates.Status): Boolean = when (status) {
        Updates.Status.IDLE -> true
        Updates.Status.UP_TO_DATE, Updates.Status.FAILED -> now - lastCheck !in 0 until MIN_GAP_MS
        else -> false
    }

    /** A separate opt-in, and at most one automatic attempt per version. */
    fun shouldAutoDownload(found: Version?, enabled: Boolean, attempted: Version?): Boolean =
        enabled && found != null && found != attempted

    /** The dialog opens once for each version found, even across restarts; the home banner stays. */
    fun shouldPrompt(found: Version?, alreadyPrompted: Version?): Boolean = found != null && found != alreadyPrompted
}
