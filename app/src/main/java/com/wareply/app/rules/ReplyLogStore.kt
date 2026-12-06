// Keeps the reply log in private app storage, shared by the listener and the app screens.
package com.wareply.app.rules

import android.content.Context
import androidx.core.content.edit

class ReplyLogStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_log", Context.MODE_PRIVATE)

    /** Only replies that were sent. Entries from older versions that were not are dropped here, once, and the file is rewritten. */
    fun read(): List<LogEntry> = synchronized(LOCK) {
        val stored = ReplyLog.decode(preferences.getString(KEY, null))
        val sent = ReplyLog.onlySent(stored)
        if (sent.size != stored.size) {
            // Keep the time of the last missing Reply button, so the check can still say so; no chat or text is kept.
            val oldNoButton = stored.filter { it.outcome == Outcome.NO_REPLY_BUTTON }.maxOfOrNull { it.at } ?: 0L
            preferences.edit {
                putString(KEY, ReplyLog.encode(sent))
                if (oldNoButton > preferences.getLong(NO_BUTTON_KEY, 0L)) putLong(NO_BUTTON_KEY, oldNoButton)
            }
        }
        sent
    }

    fun add(entry: LogEntry) = synchronized(LOCK) {
        if (!ReplyLog.isSent(entry)) return@synchronized
        val entries = ReplyLog.onlySent(ReplyLog.decode(preferences.getString(KEY, null)))
        preferences.edit { putString(KEY, ReplyLog.encode(ReplyLog.add(entries, entry))) }
    }

    /** A message came without a usable Reply button. Only the time is kept, for the Doesn't work? check. */
    fun noteNoReplyButton(at: Long) = synchronized(LOCK) { preferences.edit { putLong(NO_BUTTON_KEY, at) } }

    /** What the Doesn't work? check reads: the sent replies and the time of the last missing Reply button. */
    fun readForCheckup(): List<LogEntry> = synchronized(LOCK) {
        ReplyLog.forCheckup(read(), preferences.getLong(NO_BUTTON_KEY, 0L))
    }

    fun clear() = synchronized(LOCK) { preferences.edit { remove(KEY).remove(NO_BUTTON_KEY) } }

    private companion object {
        const val KEY = "log_v1"
        const val NO_BUTTON_KEY = "no_button_at"

        // One lock for every instance: the listener and the app keep their own stores.
        val LOCK = Any()
    }
}
