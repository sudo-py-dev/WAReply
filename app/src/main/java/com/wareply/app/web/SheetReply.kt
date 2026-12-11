// Sheet reply: a published Google Sheet (CSV) holds keyword and reply rows the user can edit anywhere.
// Pure logic. The download lives in WebClient.
package com.wareply.app.web

import com.wareply.app.rules.Rule
import java.net.URI
import java.net.URISyntaxException

object SheetReply {
    const val MAX_ROWS = 500
    const val MAX_BYTES = 128 * 1024
    const val CACHE_MS = 10 * 60 * 1000L

    data class Row(val keyword: String, val reply: String)

    /** Only a Google Sheets "publish to web" or export link over https is accepted. */
    fun validUrl(value: String): Boolean {
        val text = value.trim()
        if (!WebReply.validUrl(text)) return false
        return try {
            val uri = URI(text)
            standardPort(uri) && uri.host.equals("docs.google.com", ignoreCase = true) &&
                uri.rawPath.orEmpty().startsWith("/spreadsheets/") &&
                uri.rawPath == uri.normalize().rawPath && '%' !in uri.rawPath
        } catch (_: URISyntaxException) {
            false
        }
    }

    private val EDIT_LINK = Regex("^/spreadsheets/d/([A-Za-z0-9_-]+)(?:/(?:edit|view|copy|htmlview))?/?$")

    /**
     * The address to download. A normal share link (".../d/ID/edit?usp=sharing", optionally with
     * "gid=") is turned into its CSV export; publish and export links are left as they are.
     */
    fun csvUrl(value: String): String {
        val text = value.trim()
        if (!validUrl(text)) return text
        return try {
            val uri = URI(text)
            val id = EDIT_LINK.find(uri.path.orEmpty())?.groupValues?.get(1) ?: return text
            val gid = Regex("(?:^|[&#])gid=([0-9]+)").find(uri.rawQuery.orEmpty() + "#" + uri.rawFragment.orEmpty())
                ?.groupValues?.get(1)
            "https://docs.google.com/spreadsheets/d/$id/export?format=csv" + (gid?.let { "&gid=$it" } ?: "")
        } catch (_: URISyntaxException) {
            text
        }
    }

    /** Whether a redirect may be followed: an absolute https address on a Google host. Never a downgrade. */
    fun redirectAllowed(target: String): Boolean {
        if (!WebReply.validUrl(target)) return false
        return try {
            val uri = URI(target.trim())
            standardPort(uri) && allowedRedirect(uri.host)
        } catch (_: URISyntaxException) {
            false
        }
    }

    private fun standardPort(uri: URI): Boolean = uri.port == -1 || uri.port == 443

    /** Hosts a sheet download may be redirected to. */
    fun allowedRedirect(host: String?): Boolean {
        val name = host?.lowercase() ?: return false
        return name == "docs.google.com" || name.endsWith(".googleusercontent.com")
    }

    /** Reads CSV with quoted fields, doubled quotes and line breaks inside quotes. */
    fun parseCsv(text: String): List<List<String>> {
        if (text.length > MAX_BYTES) return emptyList()
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        val input = text.removePrefix("\uFEFF")
        fun endField() { row.add(field.toString()); field.setLength(0) }
        fun endRow() {
            endField()
            if (row.any { it.isNotBlank() }) rows.add(row)
            row = ArrayList()
        }
        while (index < input.length && rows.size < MAX_ROWS) {
            val c = input[index]
            when {
                quoted && c == '"' && input.getOrNull(index + 1) == '"' -> { field.append('"'); index += 1 }
                quoted && c == '"' -> quoted = false
                quoted -> field.append(c)
                c == '"' && field.isEmpty() -> quoted = true
                c == ',' -> endField()
                c == '\r' -> Unit
                c == '\n' -> endRow()
                else -> field.append(c)
            }
            index += 1
        }
        if (!quoted && rows.size < MAX_ROWS && (field.isNotEmpty() || row.isNotEmpty())) endRow()
        return rows
    }

    /** Rows with a keyword and a reply. A first row that says keyword/reply is a header and is skipped. */
    fun rows(text: String): List<Row> {
        val parsed = parseCsv(text).mapNotNull { cells ->
            val keyword = cells.getOrNull(0)?.trim().orEmpty()
            val reply = cells.getOrNull(1)?.let(WebReply::cleanReply) ?: return@mapNotNull null
            if (keyword.length !in 1..Rule.MAX_MESSAGE || keyword.any(Char::isISOControl)) null else Row(keyword, reply)
        }
        val first = parsed.firstOrNull()
        val header = first != null && first.keyword.lowercase() in HEADERS && first.reply.lowercase() in REPLY_HEADERS
        return if (header) parsed.drop(1) else parsed
    }

    /** First row, top to bottom, whose keyword appears in the message. Case does not matter. */
    fun find(rows: List<Row>, message: String): String? {
        val text = message.lowercase()
        return rows.firstOrNull { text.contains(it.keyword.lowercase()) }?.reply
    }

    /** What a test of the sheet link found. A bad link shape is caught before any download. */
    enum class SheetCheck { BAD_LINK, UNREACHABLE, NO_ROWS, OK }

    /**
     * What a test download means: [code] the last HTTP status (null when nothing answered) and
     * [text] the CSV body (null when none came back, such as a sign-in page). Rows are counted
     * only from a real answer, so an empty or odd one says the sheet cannot be reached.
     */
    fun diagnose(code: Int?, text: String?): Pair<SheetCheck, Int> {
        if (code == null || code !in 200..299 || text == null) return SheetCheck.UNREACHABLE to 0
        val found = rows(text)
        return if (found.isEmpty()) SheetCheck.NO_ROWS to 0 else SheetCheck.OK to found.size
    }

    private val HEADERS = setOf("keyword", "keywords", "trigger", "message")
    private val REPLY_HEADERS = setOf("reply", "answer", "response")
}
