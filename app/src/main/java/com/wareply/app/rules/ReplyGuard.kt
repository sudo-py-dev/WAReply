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
    private val inFlight = LinkedHashSet<String>()

    /** Whether a reply to [chat] may start now. [now] is a monotonic clock in milliseconds. */
    fun check(chat: String, now: Long, limits: LoopLimits): Result {
        if (chat in inFlight) return Result.COOLDOWN
        if (lastSent[chat]?.let { now - it < limits.cooldownMs } == true) return Result.COOLDOWN
        while (sends.isNotEmpty() && now - sends.first() > RATE_WINDOW_MS) sends.removeFirst()
        return if (sends.size + inFlight.size < limits.perMinute) Result.OK else Result.RATE_LIMIT
    }

    /** A reply to [chat] was chosen and is waiting to be sent. */
    fun begin(chat: String) {
        inFlight.add(chat)
    }

    /** The reply to [chat] was handed to the chat app. Starts the pause and counts toward the per-minute cap. */
    fun sent(chat: String, now: Long) {
        inFlight.remove(chat)
        lastSent.remove(chat)
        lastSent[chat] = now
        if (lastSent.size > MAX_CHATS) lastSent.keys.firstOrNull()?.let(lastSent::remove)
        sends.addLast(now)
    }

    /** The reply to [chat] was dropped before it was sent. */
    fun dropped(chat: String) {
        inFlight.remove(chat)
    }

    /** Forgets every waiting reply, for when the listener disconnects and its waiting replies are dropped. */
    fun clearInFlight() {
        inFlight.clear()
    }

    companion object {
        const val RATE_WINDOW_MS = 60_000L
        private const val MAX_CHATS = 500
    }
}
