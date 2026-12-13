// Identifies one Android listener connection and limits it to fresh messages.
package com.wareply.app.service

import com.wareply.app.rules.Conversation
import com.wareply.app.rules.OptCommand

/** A display name or group title alone cannot authorize a replacement reply action. */
internal fun sameReplyRecipient(original: Conversation, current: Conversation): Boolean {
    if (original.source != current.source || original.group != current.group) return false
    if (original.id != null || current.id != null) return original.id != null && original.id == current.id
    return !original.group && original.number != null && original.number == current.number
}

internal class ListenerSession(private val connectedAt: Long) {
    class Command(val at: Long, val kind: OptCommand, val latest: Boolean)

    private val commands = LinkedHashMap<String, Pair<Long, OptCommand>>()
    private val received = LinkedHashMap<String, Long>()
    private var forgottenCommandAt = Long.MIN_VALUE
    private var forgottenReceivedAt = Long.MIN_VALUE
    private var uninspected = 0

    fun accepts(timestamp: Long, now: Long): Boolean =
        timestamp >= connectedAt && timestamp in (now - FRESH_MS)..now

    @Synchronized
    fun notificationQueued() {
        uninspected++
    }

    @Synchronized
    fun notificationInspected() {
        uninspected--
    }

    @Synchronized
    fun handOver(send: () -> Boolean): Boolean = uninspected == 0 && send()

    @Synchronized
    fun isLastStop(chat: String, at: Long): Boolean = commands[chat] == (at to OptCommand.STOP)

    /** Applies commands in message order and reports whether the newest message can get a final reply. */
    @Synchronized
    fun recordCommands(chat: String, batch: List<Command>, apply: (OptCommand) -> Boolean): Boolean {
        var lastReply = false
        for (command in batch.sortedBy { it.at }) {
            val applied = recordCommand(chat, command.at, command.kind, apply)
            if (command.latest) lastReply = applied
        }
        return lastReply && commands[chat]?.second == OptCommand.STOP
    }

    private fun recordCommand(chat: String, at: Long, command: OptCommand, apply: (OptCommand) -> Boolean): Boolean {
        val previous = commands[chat]
        if (previous != null && (at < previous.first || (at == previous.first && previous.second == OptCommand.STOP))) return false
        if (command == OptCommand.RESUME && (at == previous?.first || at <= forgottenCommandAt)) return false
        val result = apply(command)
        commands.remove(chat)
        commands[chat] = at to command
        if (commands.size > MAX_TRACKED) {
            val oldest = commands.entries.first()
            forgottenCommandAt = maxOf(forgottenCommandAt, oldest.value.first)
            commands.remove(oldest.key)
        }
        return result
    }

    @Synchronized
    fun recordReceived(key: String, at: Long): Boolean {
        if (at <= (received[key] ?: forgottenReceivedAt)) return false
        received.remove(key)
        received[key] = at
        if (received.size > MAX_TRACKED) {
            val oldest = received.entries.first()
            forgottenReceivedAt = maxOf(forgottenReceivedAt, oldest.value)
            received.remove(oldest.key)
        }
        return true
    }

    private companion object {
        const val FRESH_MS = 60_000L
        const val MAX_TRACKED = 512
    }
}
