// Tracks background saves so a change shows at once and falls back to what is on disk if a save fails.
package com.wareply.app.ui

/** Not thread-safe: the view model calls it only on the main thread. */
internal class WriteTracker<T>(committed: T) {
    /** The last value that reached the disk. */
    var committed: T = committed
        private set
    private var pending = 0

    val saving: Boolean get() = pending > 0

    fun start() {
        pending++
    }

    /**
     * Records a finished save of [value]. Returns what the screen should show instead, or null
     * to keep what it shows. A failure rolls back only once no other save is still running,
     * so a later change that may still succeed is not undone early.
     */
    fun finish(value: T, saved: Boolean): T? {
        pending = (pending - 1).coerceAtLeast(0)
        if (saved) {
            committed = value
            return null
        }
        return if (pending == 0) committed else null
    }

    /** Takes a value read from disk, unless a save is running and would be overwritten by it. */
    fun reload(value: T): Boolean {
        if (saving) return false
        committed = value
        return true
    }
}
