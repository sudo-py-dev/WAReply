// Remembers which chats were answered, when, and by which rule: for pauses, first-message rules
// and follow-ups.
// Chat names are stored only as truncated SHA-256 hashes.
package com.wareply.app.rules

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

/**
 * Two stores with different lifetimes. [preferences] holds pauses and the last turn: entries a pause no longer needs are
 * dropped, and the oldest go first when it is full. [marks] holds what must outlive any pause: that a chat was answered
 * at all (for first-message rules) and once-per-chat marks. Marks are dropped only for the chats that wrote least recently,
 * and only past [maxMarkChats] chats, so a busy phone does not greet old customers again.
 */
class HistoryStore(
    private val preferences: SharedPreferences,
    private val marks: SharedPreferences = preferences,
    private val maxMarkChats: Int = MAX_MARK_CHATS,
) : ReplyHistory {
    constructor(context: Context) : this(
        context.getSharedPreferences("reply_history", Context.MODE_PRIVATE),
        context.getSharedPreferences("reply_marks", Context.MODE_PRIVATE),
    )

    private val lock = Any()
    private var marksSeparated = marks === preferences

    override fun isNewChat(chatKey: String): Boolean = synchronized(lock) {
        separateMarks()
        val seen = SEEN + hash(chatKey)
        // Until the move to the marks store has succeeded, a mark may still be in the old file; never greet such a chat again.
        !marks.contains(seen) && !preferences.contains(seen)
    }

    override fun lastReply(ruleId: String, chatKey: String): Long? = synchronized(lock) {
        val key = LAST + ruleId + ":" + hash(chatKey)
        if (preferences.contains(key)) preferences.getLong(key, 0L) else null
    }

    override fun lastRule(chatKey: String): Pair<String, Long>? = synchronized(lock) {
        parseTurn(preferences.getString(TURN + hash(chatKey), null))
    }

    override fun answeredOnce(ruleId: String, chatKey: String): Boolean = synchronized(lock) {
        separateMarks()
        val chat = hash(chatKey)
        marks.contains(ONCE + ruleId + ":" + chat) || preferences.contains(LAST + ruleId + ":" + chat)
    }

    /**
     * Records a sent reply. Pause entries older than the longest possible pause are dropped, and the oldest beyond
     * [MAX_ENTRIES]. The chat's seen mark and a [once] mark go to the marks store, which is written only when something
     * there changes: the first reply in a chat, a new once mark, or at most once a day to keep the chat's mark fresh.
     */
    @SuppressLint("UseKtx")
    fun record(ruleId: String, chatKey: String, nowMillis: Long, once: Boolean = false) = synchronized(lock) {
        separateMarks()
        val chat = hash(chatKey)
        // Written to disk before returning: a process kill right after a send must not lose the marks.
        recordMarks(chat, ruleId, nowMillis, once)?.commit()

        val editor = preferences.edit()
            .putLong(LAST + ruleId + ":" + chat, nowMillis)
            .putString(TURN + chat, "$ruleId|$nowMillis")
        val oldest = nowMillis - Rule.MAX_PAUSE * 60_000L
        val stamps = preferences.all.mapNotNull { (key, value) ->
            when {
                key.startsWith(LAST) && value is Long -> key to value
                key.startsWith(TURN) && value is String -> parseTurn(value)?.let { key to it.second }
                else -> null
            }
        }
        stamps.filter { (_, at) -> at < oldest }.forEach { editor.remove(it.first) }
        // Keep the store bounded even on very busy phones.
        if (stamps.size > MAX_ENTRIES) {
            stamps.sortedBy { it.second }.take(stamps.size - MAX_ENTRIES).forEach { editor.remove(it.first) }
        }
        editor.commit()
    }

    /** The edit for the marks store, or null when nothing there changes. */
    @SuppressLint("UseKtx")
    private fun recordMarks(chat: String, ruleId: String, nowMillis: Long, once: Boolean): SharedPreferences.Editor? {
        val seen = marks.getLong(SEEN + chat, Long.MIN_VALUE)
        val onceKey = ONCE + ruleId + ":" + chat
        val newChat = !marks.contains(SEEN + chat)
        val fresh = newChat || nowMillis - seen >= MARK_REFRESH_MS
        val newOnce = once && !marks.contains(onceKey)
        if (!fresh && !newOnce) return null
        val editor = marks.edit()
        if (fresh) editor.putLong(SEEN + chat, nowMillis)
        if (newOnce) editor.putLong(onceKey, nowMillis)
        if (newChat) MarkLimit.oldestChats(marks.all, maxMarkChats - 1).forEach { old -> markKeys(old).forEach(editor::remove) }
        return editor
    }

    /** Every key in the marks store that belongs to the hashed chat [chat]. */
    private fun markKeys(chat: String): List<String> =
        marks.all.keys.filter { it == SEEN + chat || (it.startsWith(ONCE) && it.endsWith(":$chat")) }

    /**
     * Older versions kept the marks with the pause entries, where a full store dropped them. They are moved to the marks
     * store once, the first time this store is used.
     */
    @SuppressLint("UseKtx", "ApplySharedPref")
    private fun separateMarks() {
        if (marksSeparated) return
        val old = preferences.all.filter { (key, value) -> (key.startsWith(SEEN) || key.startsWith(ONCE)) && value is Long }
        if (old.isNotEmpty()) {
            val into = marks.edit()
            old.forEach { (key, value) -> if (!marks.contains(key)) into.putLong(key, value as Long) }
            if (!into.commit()) return
            val from = preferences.edit()
            old.keys.forEach(from::remove)
            if (!from.commit()) return
        }
        marksSeparated = true
    }

    /**
     * Moves everything saved for the chat key [old] (seen mark, last turn, pauses and once-per-chat marks of every rule) to
     * [new], for a chat that now has a stable id. Entries already saved under [new] win. Returns true when something moved.
     */
    fun moveChat(old: String, new: String): Boolean = synchronized(lock) {
        if (old == new) return false
        separateMarks()
        val from = hash(old)
        val to = hash(new)
        val movedMarks = move(marks, from) { key ->
            when {
                key == SEEN + from -> SEEN + to
                key.startsWith(ONCE) && key.endsWith(":$from") -> key.removeSuffix(from) + to
                else -> null
            }
        }
        val movedTurns = move(preferences, from) { key ->
            when {
                key == TURN + from -> TURN + to
                key.startsWith(LAST) && key.endsWith(":$from") -> key.removeSuffix(from) + to
                else -> null
            }
        }
        movedMarks || movedTurns
    }

    @SuppressLint("UseKtx", "ApplySharedPref")
    private fun move(store: SharedPreferences, from: String, target: (String) -> String?): Boolean {
        val editor = store.edit()
        var moved = false
        store.all.forEach { (key, value) ->
            if (!key.endsWith(from)) return@forEach
            val to = target(key) ?: return@forEach
            if (!store.contains(to)) {
                when (value) {
                    is Long -> editor.putLong(to, value)
                    is String -> editor.putString(to, value)
                    else -> Unit
                }
            }
            editor.remove(key)
            moved = true
        }
        if (moved) editor.commit()
        return moved
    }

    private companion object {
        const val SEEN = MarkLimit.SEEN
        const val LAST = "last:"
        const val TURN = "turn:"
        const val ONCE = MarkLimit.ONCE
        const val MAX_ENTRIES = 2000

        /** Chats whose marks are kept. Each costs about 60 bytes, so the store stays under a megabyte. */
        const val MAX_MARK_CHATS = 10_000

        /** A chat's seen mark is rewritten at most this often, so busy chats stay recent without a write per reply. */
        const val MARK_REFRESH_MS = 24L * 60 * 60 * 1000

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

/** Which chats lose their marks when the marks store is full: those whose seen mark is oldest. Pure, for tests. */
internal object MarkLimit {
    const val SEEN = "seen:"
    const val ONCE = "once:"

    /** The hashed chats to drop from [all] so that at most [keep] chats remain, least recently seen first. */
    fun oldestChats(all: Map<String, *>, keep: Int): List<String> {
        val seen = HashMap<String, Long>()
        val onceOnly = HashMap<String, Long>()
        all.forEach { (key, value) ->
            val at = value as? Long ?: return@forEach
            when {
                key.startsWith(SEEN) -> seen[key.removePrefix(SEEN)] = at
                key.startsWith(ONCE) -> key.substringAfterLast(':').let { chat -> onceOnly[chat] = maxOf(onceOnly[chat] ?: at, at) }
            }
        }
        // A chat's age is its seen mark; once marks only date a chat that has no seen mark.
        val age = onceOnly + seen
        if (age.size <= keep) return emptyList()
        return age.entries.sortedBy { it.value }.take(age.size - keep.coerceAtLeast(0)).map { it.key }
    }
}
