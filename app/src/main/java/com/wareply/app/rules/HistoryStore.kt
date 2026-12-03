// Remembers which chats were answered and when, for rule pauses and first-message rules.
// Chat names are stored only as truncated SHA-256 hashes.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import java.security.MessageDigest

class HistoryStore(context: Context) : ReplyHistory {
    private val preferences = context.getSharedPreferences("reply_history", Context.MODE_PRIVATE)
    private val lock = Any()

    override fun isNewChat(chatKey: String): Boolean =
        synchronized(lock) { !preferences.contains(SEEN + hash(chatKey)) }

    override fun lastReply(ruleId: String, chatKey: String): Long? = synchronized(lock) {
        val key = LAST + ruleId + ":" + hash(chatKey)
        if (preferences.contains(key)) preferences.getLong(key, 0L) else null
    }

    /** Records a sent reply and drops entries older than the longest possible pause. */
    @SuppressLint("UseKtx")
    fun record(ruleId: String, chatKey: String, nowMillis: Long) = synchronized(lock) {
        val chat = hash(chatKey)
        val editor = preferences.edit()
            .putLong(SEEN + chat, nowMillis)
            .putLong(LAST + ruleId + ":" + chat, nowMillis)
        val entries = preferences.all.filterValues { it is Long }.mapValues { it.value as Long }
        val oldest = nowMillis - Rule.MAX_PAUSE * 60_000L
        entries.filter { it.key.startsWith(LAST) && it.value < oldest }.keys.forEach(editor::remove)
        // Keep the store bounded even on very busy phones.
        if (entries.size > MAX_ENTRIES) {
            entries.entries.sortedBy { it.value }.take(entries.size - MAX_ENTRIES).forEach { editor.remove(it.key) }
        }
        editor.apply()
    }

    @SuppressLint("UseKtx")
    fun clear() = synchronized(lock) { preferences.edit().clear().apply() }

    private companion object {
        const val SEEN = "seen:"
        const val LAST = "last:"
        const val MAX_ENTRIES = 2000

        fun hash(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray())
                .take(16)
                .joinToString("") { "%02x".format(it) }
    }
}
