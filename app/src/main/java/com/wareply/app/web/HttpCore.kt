// The one place WAReply talks HTTP. Every request has a connect, read and total time limit, never
// follows a redirect by itself, reads a bounded body, and turns any network failure into a result
// instead of an exception. Callers check the address (https only) before they call this.
package com.wareply.app.web

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

/**
 * What came back. [code] is null when no answer arrived (offline, DNS, TLS, timeout). [body] is set
 * only for a 200 answer that fit the size and time limits. [location] is a redirect target, never followed.
 */
internal class HttpResult(
    val code: Int?,
    val body: ByteArray? = null,
    val contentType: String? = null,
    val location: String? = null,
    val retryAfterSeconds: Int? = null,
)

internal object HttpCore {
    const val CONNECT_MS = 8_000
    const val READ_MS = 8_000

    /** The longest a whole answer may take to arrive, however slowly the server sends it. */
    const val TOTAL_MS = 15_000L
    const val MAX_RETRY_AFTER_SECONDS = 3_600

    /** One request. Never throws for network trouble. [payload] null means GET. */
    fun exchange(
        url: URL,
        payload: ByteArray?,
        headers: List<Pair<String, String>> = emptyList(),
        maxBytes: Int = WebReply.MAX_RESPONSE_BYTES,
        readMs: Int = READ_MS,
        totalMs: Long = TOTAL_MS,
    ): HttpResult {
        val started = System.nanoTime()
        return try {
            val connection = url.openConnection() as? HttpURLConnection ?: return HttpResult(null)
            try {
                connection.connectTimeout = CONNECT_MS
                connection.readTimeout = readMs
                connection.instanceFollowRedirects = false
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                if (payload != null) {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setFixedLengthStreamingMode(payload.size)
                    if (headers.none { it.first.equals("Content-Type", ignoreCase = true) }) {
                        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    connection.outputStream.use { it.write(payload) }
                }
                val code = connection.responseCode
                val type = connection.contentType
                val location = connection.getHeaderField("Location")
                val retry = retryAfter(connection.getHeaderField("Retry-After"))
                if (code != HttpURLConnection.HTTP_OK) return HttpResult(code, null, type, location, retry)
                val body = connection.inputStream.use { readBounded(it, maxBytes, started, totalMs) }
                HttpResult(code, body, type, location, retry)
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            HttpResult(null)
        } catch (_: SecurityException) {
            HttpResult(null)
        } catch (_: IllegalArgumentException) {
            HttpResult(null)
        }
    }

    /** The bytes, or null when the body is larger than [limit] or takes longer than [totalMs]. */
    fun readBounded(input: InputStream, limit: Int, startedNanos: Long = System.nanoTime(), totalMs: Long = TOTAL_MS): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(2048)
        while (true) {
            if ((System.nanoTime() - startedNanos) / 1_000_000 > totalMs) return null
            val count = input.read(buffer)
            if (count < 0) return out.toByteArray()
            if (out.size() + count > limit) return null
            out.write(buffer, 0, count)
        }
    }

    /** Seconds from a Retry-After header written as a number, kept between 0 and an hour. A date or junk gives null. */
    fun retryAfter(value: String?): Int? =
        value?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) && it.length <= 7 }
            ?.toInt()?.coerceIn(0, MAX_RETRY_AFTER_SECONDS)

    private val CHARSET = Regex("charset\\s*=\\s*\"?([A-Za-z0-9._:-]+)", RegexOption.IGNORE_CASE)

    /** Text from [bytes] in the charset the server named, or UTF-8 when it named none or an unknown one. */
    fun decode(bytes: ByteArray, contentType: String?): String {
        val name = contentType?.let { CHARSET.find(it)?.groupValues?.get(1) }
        val charset = try {
            if (name == null) Charsets.UTF_8 else Charset.forName(name)
        } catch (_: IllegalArgumentException) {
            Charsets.UTF_8
        }
        return String(bytes, charset).removePrefix("\uFEFF")
    }
}
