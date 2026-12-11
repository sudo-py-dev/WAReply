// Keeps sheet rows between messages. A failed download, or a downloaded sheet with no usable
// keyword rows, keeps the older rows and is not tried again for a minute, so an offline phone or
// a broken sheet does not wait on the network for every incoming message.
package com.wareply.app.web

class SheetCache(
    private val clock: () -> Long,
    private val download: (String) -> String,
) {
    private class Entry(val at: Long, val rows: List<SheetReply.Row>)

    private val entries = object : LinkedHashMap<String, Entry>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > MAX_SHEETS
    }
    private val failedAt = object : LinkedHashMap<String, Long>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > MAX_SHEETS
    }

    // One lock per sheet: callers of the same sheet share one download, other sheets never wait on it.
    // A lock lives only while someone uses it, so it can never be dropped under a waiting caller.
    private class Gate {
        var users = 0
    }

    private val gates = HashMap<String, Gate>()

    /** Rows for [url]: fresh from cache, freshly downloaded, or the older rows when the download fails. */
    fun rows(url: String): List<SheetReply.Row> {
        val gate = synchronized(this) { gates.getOrPut(url) { Gate() }.also { it.users++ } }
        try {
            synchronized(gate) { return load(url) }
        } finally {
            synchronized(this) { if (--gate.users == 0) gates.remove(url) }
        }
    }

    private fun load(url: String): List<SheetReply.Row> {
        val now = clock()
        val (cached, failed) = synchronized(this) { entries[url] to failedAt[url] }
        if (cached != null && now - cached.at < SheetReply.CACHE_MS) return cached.rows
        if (failed != null && now - failed < RETRY_AFTER_FAILURE_MS) return cached?.rows.orEmpty()
        val text = download(url)
        // A failed download, or a sheet with no usable keyword rows, keeps the older rows.
        val rows = if (text.isEmpty()) emptyList() else SheetReply.rows(text)
        if (rows.isEmpty()) {
            synchronized(this) { failedAt[url] = now }
            return cached?.rows.orEmpty()
        }
        synchronized(this) {
            entries[url] = Entry(now, rows)
            failedAt.remove(url)
        }
        return rows
    }

    /** True while [url]'s last download failed or had no usable rows, so a reply can say it came from older rows. */
    fun failing(url: String): Boolean = synchronized(this) { failedAt[url] != null }

    companion object {
        const val RETRY_AFTER_FAILURE_MS = 60_000L
        const val MAX_SHEETS = 20
    }
}
