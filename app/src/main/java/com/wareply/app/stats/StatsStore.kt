// Keeps reply statistics in private app storage, shared by the listener and the app screens.
package com.wareply.app.stats

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate
import com.wareply.app.rules.boundedJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class StatsStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_stats", Context.MODE_PRIVATE)

    fun read(): Stats = synchronized(LOCK) { decode(preferences.getString(KEY, null)) }

    fun recordReceived(today: LocalDate = LocalDate.now()) = update { it.received(today) }

    fun recordReplied(ruleId: String, today: LocalDate = LocalDate.now()) = update { it.replied(today, ruleId) }

    fun clear() = synchronized(LOCK) { preferences.edit { remove(KEY) } }

    private fun update(change: (Stats) -> Stats) = synchronized(LOCK) {
        val stats = change(decode(preferences.getString(KEY, null)))
        preferences.edit { putString(KEY, json.encodeToString(Stats.serializer(), stats)) }
    }

    companion object {
        private const val KEY = "stats_v1"

        // 30 days and 200 rules come to about 15,000 characters; anything far beyond is damaged.
        internal const val MAX_JSON_CHARS = 64 * 1024
        private const val MAX_JSON_DEPTH = 4
        private const val MAX_JSON_SEPARATORS = 2_000

        // One lock for every instance: the listener and the app keep their own stores.
        private val LOCK = Any()
        private val json = Json { ignoreUnknownKeys = true }

        /** Unreadable or negative data starts over instead of crashing the listener. */
        fun decode(encoded: String?): Stats {
            if (encoded == null || !boundedJson(encoded, MAX_JSON_CHARS, MAX_JSON_DEPTH, MAX_JSON_SEPARATORS)) return Stats()
            return try {
                val stats = json.decodeFromString(Stats.serializer(), encoded)
                stats.copy(
                    days = stats.days.mapValues { (_, d) -> DayCount(d.received.coerceAtLeast(0), d.replied.coerceAtLeast(0)) },
                    rules = stats.rules.filterValues { it > 0 },
                    totalReplies = stats.totalReplies.coerceAtLeast(0),
                )
            } catch (_: SerializationException) {
                Stats()
            } catch (_: IllegalArgumentException) {
                Stats()
            }
        }
    }
}
