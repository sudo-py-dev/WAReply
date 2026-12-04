// Identifies one Android listener connection and limits it to fresh messages.
package com.wareply.app.service

internal class ListenerSession(private val connectedAt: Long) {
    fun accepts(timestamp: Long, now: Long): Boolean =
        timestamp >= connectedAt && timestamp in (now - FRESH_MS)..now

    private companion object {
        const val FRESH_MS = 60_000L
    }
}
