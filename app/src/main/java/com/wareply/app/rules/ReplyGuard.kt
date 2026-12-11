// Stops reply loops and floods: a pause after a reply in one chat and a cap per minute overall.
package com.wareply.app.rules

/**
 * Counts only replies that were really sent. A chat whose reply is still waiting (its delay or a network answer) is
 * blocked by its own in-flight mark, so a second message cannot start a second reply. A reply that is dropped for any
 * reason clears that mark and uses up neither the pause nor the per-minute budget.
 */
class ReplyGuard {
    enum class Result { OK, COOLDOWN, RATE_LIMIT }

    private val lastSent = LinkedHashMap<String, Long>()
    private val sends = ArrayDeque<Long>()
    class Ticket internal constructor(internal val chat: String, internal val onCancel: () -> Unit) {
        @Volatile var cancelled = false
            internal set
    }

    private val inFlight = LinkedHashMap<String, Ticket>()
    private val multipart = mutableSetOf<Ticket>()

    /** Whether a reply to [chat] may start now. [now] is a monotonic clock in milliseconds. */
    fun check(chat: String, now: Long, limits: LoopLimits, replace: Boolean = false): Result {
        val waiting = chat in inFlight
        if (waiting && !replace) return Result.COOLDOWN
        if (lastSent[chat]?.let { now - it < limits.cooldownMs } == true) return Result.COOLDOWN
        while (sends.isNotEmpty() && now - sends.first() > RATE_WINDOW_MS) sends.removeFirst()
        val reserved = inFlight.size - if (waiting) 1 else 0
        return if (sends.size + reserved < limits.perMinute) Result.OK else Result.RATE_LIMIT
    }

    /** A reply to [chat] was chosen and is waiting to be sent. */
    fun begin(chat: String, onCancel: () -> Unit = {}): Ticket {
        inFlight[chat]?.let(::dropped)
        val ticket = Ticket(chat, onCancel)
        inFlight[chat] = ticket
        return ticket
    }

    /** The reply to [chat] was handed to the chat app. Starts the pause and counts toward the per-minute cap. */
    fun sent(ticket: Ticket, now: Long, hasMore: Boolean = false) {
        val chat = ticket.chat
        if (!inFlight.remove(chat, ticket)) return
        if (hasMore) multipart.add(ticket)
        lastSent.remove(chat)
        lastSent[chat] = now
        if (lastSent.size > MAX_CHATS) lastSent.keys.firstOrNull()?.let(lastSent::remove)
        sends.addLast(now)
    }

    /** The reply to [chat] was dropped before it was sent. */
    fun dropped(ticket: Ticket) {
        if (ticket.cancelled) return
        ticket.cancelled = true
        inFlight.remove(ticket.chat, ticket)
        multipart.remove(ticket)
        ticket.onCancel()
    }

    fun hasWaiting(chat: String): Boolean = chat in inFlight

    fun cancelChat(chat: String) {
        inFlight[chat]?.let(::dropped)
        multipart.filter { it.chat == chat }.forEach(::dropped)
    }

    /** Forgets every waiting reply, for when the listener disconnects and its waiting replies are dropped. */
    fun clearInFlight() {
        inFlight.values.toList().forEach(::dropped)
        multipart.toList().forEach(::dropped)
    }

    companion object {
        const val RATE_WINDOW_MS = 60_000L
        private const val MAX_CHATS = 500
    }
}
