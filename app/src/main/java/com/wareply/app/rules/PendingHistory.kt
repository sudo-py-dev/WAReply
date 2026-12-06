// Replies that are scheduled but not sent yet. They count as answered for the rules, so a delayed
// rule cannot fire twice, but they reach the stored history only when the reply is really sent.
// A reply that never goes out (listener disconnected, automation turned off, cancelled, process
// killed) leaves no mark, and the chat can be answered next time.
package com.wareply.app.rules

class PendingHistory(
    private val stored: ReplyHistory,
    private val save: (ruleId: String, chatKey: String, nowMillis: Long, once: Boolean) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) : ReplyHistory {
    private class Hold(val ruleId: String, val chatKey: String, val at: Long, val once: Boolean)

    private val holds = LinkedHashMap<Long, Hold>()
    private var next = 1L

    /** Marks a reply as scheduled. Returns the id to pass to [commit] or [release]. */
    @Synchronized
    fun hold(ruleId: String, chatKey: String, nowMillis: Long, once: Boolean): Long {
        dropExpired()
        val id = next++
        holds[id] = Hold(ruleId, chatKey, nowMillis, once)
        return id
    }

    /** The reply was sent: move its mark into the stored history. */
    @Synchronized
    fun commit(id: Long) {
        val hold = holds[id] ?: return
        // Saved before the hold is dropped, under the same lock, so a reader always sees one of the two.
        save(hold.ruleId, hold.chatKey, hold.at, hold.once)
        holds.remove(id)
    }

    /** The reply will not be sent: forget its mark. */
    @Synchronized
    fun release(id: Long) {
        holds.remove(id)
    }

    @Synchronized
    fun releaseAll() = holds.clear()

    @Synchronized
    private fun dropExpired() {
        val limit = clock() - HOLD_MS
        holds.values.removeAll { it.at < limit }
    }

    @Synchronized
    private fun live(): List<Hold> {
        dropExpired()
        return holds.values.toList()
    }

    override fun isNewChat(chatKey: String): Boolean =
        stored.isNewChat(chatKey) && live().none { it.chatKey == chatKey }

    override fun lastReply(ruleId: String, chatKey: String): Long? {
        val held = live().filter { it.ruleId == ruleId && it.chatKey == chatKey }.maxOfOrNull { it.at }
        val saved = stored.lastReply(ruleId, chatKey)
        return if (held == null) saved else maxOf(held, saved ?: held)
    }

    override fun lastRule(chatKey: String): Pair<String, Long>? {
        val held = live().filter { it.chatKey == chatKey }.maxByOrNull { it.at }?.let { it.ruleId to it.at }
        val saved = stored.lastRule(chatKey)
        return when {
            held == null -> saved
            saved == null -> held
            else -> if (held.second >= saved.second) held else saved
        }
    }

    override fun answeredOnce(ruleId: String, chatKey: String): Boolean =
        stored.answeredOnce(ruleId, chatKey) || live().any { it.ruleId == ruleId && it.chatKey == chatKey }

    private companion object {
        /** Longest delay (300 s) plus a slow web answer plus slack. A mark older than this is stale. */
        const val HOLD_MS = 10 * 60 * 1000L
    }
}
