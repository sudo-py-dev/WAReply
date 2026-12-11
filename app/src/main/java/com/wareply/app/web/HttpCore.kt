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
import java.util.concurrent.FutureTask
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

/**
 * What came back. [code] is null when no answer arrived (offline, DNS, TLS, timeout). [body] is set
 * only for a 200 answer that fit the size and time limits. [location] is a redirect target, never followed.
 */
internal class HttpResult(
    val code: Int?,
    val body: ByteArray? = null,
    val contentType: String? = null,
    val location: String? = null,
)

internal object HttpCore {
    const val CONNECT_MS = 8_000
    const val READ_MS = 8_000

    /** The longest a whole answer may take to arrive, however slowly the server sends it. */
    const val TOTAL_MS = 15_000L

    // A platform socket or DNS lookup may ignore interruption. Isolate it from the reply workers
    // and cap outstanding exchanges, including ones whose callers have already timed out.
    private val transport = ThreadPoolExecutor(
        0, 8, 30, TimeUnit.SECONDS, SynchronousQueue(),
        { task -> Thread(task, "WAReply HTTP").apply { isDaemon = true } },
    )

    /** One request. Never throws for network trouble. [payload] null means GET. */
    fun exchange(
        url: URL,
        payload: ByteArray?,
        headers: List<Pair<String, String>> = emptyList(),
        maxBytes: Int = WebReply.MAX_RESPONSE_BYTES,
        readMs: Int = READ_MS,
        totalMs: Long = TOTAL_MS,
        allowed: () -> Boolean = { true },
    ): HttpResult {
        val started = System.nanoTime()
        val partial = AtomicReference(HttpResult(null))
        val exchange = FutureTask {
            perform(url, payload, headers, maxBytes, readMs, started, totalMs, partial, allowed)
        }
        return try {
            transport.execute(exchange)
            val remaining = TimeUnit.MILLISECONDS.toNanos(totalMs) - (System.nanoTime() - started)
            exchange.get(remaining, TimeUnit.NANOSECONDS)
        } catch (_: TimeoutException) {
            exchange.cancel(true)
            partial.get()
        } catch (_: InterruptedException) {
            exchange.cancel(true)
            Thread.currentThread().interrupt()
            partial.get()
        } catch (_: RejectedExecutionException) {
            partial.get()
        } catch (error: java.util.concurrent.ExecutionException) {
            throw error.cause ?: error
        }
    }

    private fun perform(
        url: URL,
        payload: ByteArray?,
        headers: List<Pair<String, String>>,
        maxBytes: Int,
        readMs: Int,
        started: Long,
        totalMs: Long,
        partial: AtomicReference<HttpResult>,
        allowed: () -> Boolean,
    ): HttpResult {
        fun expired() = Thread.currentThread().isInterrupted || System.nanoTime() - started >= TimeUnit.MILLISECONDS.toNanos(totalMs)
        return try {
            if (expired() || !allowed()) return partial.get()
            val connection = url.openConnection() as? HttpURLConnection ?: return HttpResult(null)
            try {
                val remaining = (totalMs - TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)).coerceAtLeast(1L)
                connection.connectTimeout = minOf(CONNECT_MS.toLong(), remaining).toInt()
                connection.readTimeout = minOf(readMs.toLong(), remaining).toInt()
                connection.instanceFollowRedirects = false
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                if (payload != null) {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setFixedLengthStreamingMode(payload.size)
                    if (headers.none { it.first.equals("Content-Type", ignoreCase = true) }) {
                        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    if (expired() || !allowed()) return partial.get()
                    connection.outputStream.use {
                        if (expired() || !allowed()) return partial.get()
                        it.write(payload)
                    }
                }
                if (expired() || (payload == null && !allowed())) return partial.get()
                val code = connection.responseCode
                val type = connection.contentType
                val location = connection.getHeaderField("Location")
                if (expired()) return partial.get()
                val head = HttpResult(code, null, type, location)
                partial.set(head)
                if (code != HttpURLConnection.HTTP_OK) return head
                val body = connection.inputStream.use { readBounded(it, maxBytes, started, totalMs) }
                HttpResult(code, body, type, location)
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            partial.get()
        } catch (_: SecurityException) {
            partial.get()
        } catch (_: IllegalArgumentException) {
            partial.get()
        }
    }

    /** The bytes, or null when the body is larger than [limit] or takes longer than [totalMs]. */
    fun readBounded(input: InputStream, limit: Int, startedNanos: Long = System.nanoTime(), totalMs: Long = TOTAL_MS): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(2048)
        while (true) {
            if ((System.nanoTime() - startedNanos) / 1_000_000 > totalMs) return null
            val count = input.read(buffer)
            if (Thread.currentThread().isInterrupted || (System.nanoTime() - startedNanos) / 1_000_000 > totalMs) return null
            if (count < 0) return out.toByteArray()
            if (out.size() + count > limit) return null
            out.write(buffer, 0, count)
        }
    }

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
