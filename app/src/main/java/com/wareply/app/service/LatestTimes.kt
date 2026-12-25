// Remembers how far each notification or chat was handled, so nothing is handled twice.
package com.wareply.app.service

/** The latest time for each key. It holds up to [limit] keys and forgets the oldest first. */
internal class LatestTimes(private val limit: Int = 256) {
    private val times = LinkedHashMap<String, Long>()

    /** Whether [time] is later than anything remembered for [key]. */
    fun isNew(key: String, time: Long): Boolean = time > (times[key] ?: 0L)

    fun remember(key: String, time: Long) {
        times[key] = time
        if (times.size > limit) times.keys.firstOrNull()?.let(times::remove)
    }
}
