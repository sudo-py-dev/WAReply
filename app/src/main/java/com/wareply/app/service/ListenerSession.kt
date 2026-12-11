// Identifies one Android listener connection and limits it to fresh messages.
package com.wareply.app.service

import com.wareply.app.rules.Conversation

/** A display name or group title alone cannot authorize a replacement reply action. */
internal fun sameReplyRecipient(original: Conversation, current: Conversation): Boolean {
    if (original.source != current.source || original.group != current.group) return false
    if (original.id != null || current.id != null) return original.id != null && original.id == current.id
    return !original.group && original.number != null && original.number == current.number
}

internal class ListenerSession(private val connectedAt: Long) {
    fun accepts(timestamp: Long, now: Long): Boolean =
        timestamp >= connectedAt && timestamp in (now - FRESH_MS)..now

    private companion object {
        const val FRESH_MS = 60_000L
    }
}
