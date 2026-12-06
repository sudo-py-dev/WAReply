// Remembers which chats were answered, when, and by which rule: for pauses, first-message rules
// and follow-ups.
// Chat names are stored only as truncated SHA-256 hashes.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

class HistoryStore(private val preferences: SharedPreferences) : ReplyHistory {
    constructor(context: Context) : this(context.getSharedPreferences("reply_history", Context.MODE_PRIVATE))

    private val lock = Any()

    override fun isNewChat(chatKey: String): Boolean =
        synchronized(lock) { !preferences.contains(SEEN + hash(chatKey)) }

    override fun lastReply(ruleId: String, chatKey: String): Long? = synchronized(lock) {
        val key = LAST + ruleId + ":" + hash(chatKey)
        if (preferences.contains(key)) preferences.getLong(key, 0L) else null
    }

    override fun lastRule(chatKey: String): Pair<String, Long>? = synchronized(lock) {
        parseTurn(preferences.getString(TURN + hash(chatKey), null))
    }

    override fun answeredOnce(ruleId: String, chatKey: String): Boolean = synchronized(lock) {
        val chat = hash(chatKey)
        preferences.contains(ONCE + ruleId + ":" + chat) || preferences.contains(LAST + ruleId + ":" + chat)
    }

    /**
     * Records a sent reply and drops entries older than the longest possible pause. A rule that
     * answers [once] per chat keeps its mark until the history is cleared.
     */
    @SuppressLint("UseKtx")
    fun record(ruleId: String, chatKey: String, nowMillis: Long, once: Boolean = false) = synchronized(lock) {
        val chat = hash(chatKey)
        val editor = preferences.edit()
            .putLong(SEEN + chat, nowMillis)
            .putLong(LAST + ruleId + ":" + chat, nowMillis)
            .putString(TURN + chat, "$ruleId|$nowMillis")
        if (once) editor.putLong(ONCE + ruleId + ":" + chat, nowMillis)
        val oldest = nowMillis - Rule.MAX_PAUSE * 60_000L
        val stamps = preferences.all.mapNotNull { (key, value) ->
            when (value) {
                is Long -> key to value
                is String -> parseTurn(value)?.let { key to it.second }
                else -> null
            }
        }
        stamps.filter { (key, at) -> !key.startsWith(SEEN) && !key.startsWith(ONCE) && at < oldest }.forEach { editor.remove(it.first) }
        // Keep the store bounded even on very busy phones.
        if (stamps.size > MAX_ENTRIES) {
            stamps.sortedBy { it.second }.take(stamps.size - MAX_ENTRIES).forEach { editor.remove(it.first) }
        }
        // Written to disk before returning: a process kill right after a send must not lose the mark.
        editor.commit()
    }

    /**
     * Moves everything saved for the chat key [old] (seen mark, last turn, pauses and once-per-chat marks of every rule) to
     * [new], for a chat that now has a stable id. Entries already saved under [new] win. Returns true when something moved.
     */
    @SuppressLint("UseKtx", "ApplySharedPref")
    fun moveChat(old: String, new: String): Boolean = synchronized(lock) {
        if (old == new) return false
        val from = hash(old)
        val to = hash(new)
        val editor = preferences.edit()
        var moved = false
        preferences.all.forEach { (key, value) ->
            val target = when {
                key == SEEN + from -> SEEN + to
                key == TURN + from -> TURN + to
                (key.startsWith(LAST) || key.startsWith(ONCE)) && key.endsWith(":$from") -> key.removeSuffix(from) + to
                else -> null
            } ?: return@forEach
            if (!preferences.contains(target)) {
                when (value) {
                    is Long -> editor.putLong(target, value)
                    is String -> editor.putString(target, value)
                    else -> Unit
                }
            }
            editor.remove(key)
            moved = true
        }
        if (moved) editor.commit()
        moved
    }

    @SuppressLint("UseKtx")
    fun clear() = synchronized(lock) { preferences.edit().clear().commit() }

    private companion object {
        const val SEEN = "seen:"
        const val LAST = "last:"
        const val TURN = "turn:"
        const val ONCE = "once:"
        const val MAX_ENTRIES = 2000

        fun parseTurn(value: String?): Pair<String, Long>? {
            val id = value?.substringBeforeLast('|', "")?.takeIf { it.isNotEmpty() } ?: return null
            val at = value.substringAfterLast('|').toLongOrNull() ?: return null
            return id to at
        }

        fun hash(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray())
                .take(16)
                .joinToString("") { "%02x".format(it) }
    }
}
