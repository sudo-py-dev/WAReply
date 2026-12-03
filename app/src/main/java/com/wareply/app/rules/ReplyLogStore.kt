// Keeps the reply log in private app storage, shared by the listener and the app screens.
package com.wareply.app.rules

import android.content.Context
import androidx.core.content.edit

class ReplyLogStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_log", Context.MODE_PRIVATE)

    fun read(): List<LogEntry> = synchronized(LOCK) { ReplyLog.decode(preferences.getString(KEY, null)) }

    fun add(entry: LogEntry) = synchronized(LOCK) {
        val entries = ReplyLog.decode(preferences.getString(KEY, null))
        preferences.edit { putString(KEY, ReplyLog.encode(ReplyLog.add(entries, entry))) }
    }

    fun clear() = synchronized(LOCK) { preferences.edit { remove(KEY) } }

    private companion object {
        const val KEY = "log_v1"

        // One lock for every instance: the listener and the app keep their own stores.
        val LOCK = Any()
    }
}
