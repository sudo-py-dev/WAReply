// Sends one message to the user's own address. Only builds with the INTERNET permission may call this.
package com.wareply.app.web

import java.net.HttpURLConnection
import java.net.URL

internal object WebClient {
    private const val TIMEOUT_MS = 8_000
    private const val AI_TIMEOUT_MS = 20_000

    /** Blocking. Returns the parsed replies, or an empty list on any failure, redirect or odd answer. */
    fun fetch(url: String, payload: String, headers: List<Pair<String, String>> = emptyList()): List<String> {
        if (!WebReply.validUrl(url)) return emptyList()
        return try {
            val connection = URL(url.trim()).openConnection() as? HttpURLConnection ?: return emptyList()
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return emptyList()
                val bytes = connection.inputStream.use { readBounded(it) }
                WebReply.parse(String(bytes, Charsets.UTF_8))
            } finally {
                connection.disconnect()
            }
        } catch (_: java.io.IOException) {
            emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    /** Blocking POST whose answer is ignored, for the reply log. Fails quietly. */
    fun post(url: String, payload: String) {
        if (!WebReply.validUrl(url)) return
        try {
            val connection = URL(url.trim()).openConnection() as? HttpURLConnection ?: return
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                connection.responseCode
            } finally {
                connection.disconnect()
            }
        } catch (_: java.io.IOException) {
            // The log is best effort and never holds up a reply.
        } catch (_: SecurityException) {
            // Same as above.
        }
    }

    /** Blocking GET of a published sheet. Follows up to 3 redirects, only to Google hosts. Empty on any failure. */
    fun download(url: String): String {
        var current = url.trim()
        repeat(4) {
            if (!SheetReply.validUrl(current) && it == 0) return ""
            if (it > 0 && !(WebReply.validUrl(current) && SheetReply.allowedRedirect(URL(current).host))) return ""
            try {
                val connection = URL(current).openConnection() as? HttpURLConnection ?: return ""
                try {
                    connection.connectTimeout = TIMEOUT_MS
                    connection.readTimeout = TIMEOUT_MS
                    connection.instanceFollowRedirects = false
                    val code = connection.responseCode
                    if (code in 301..308 && code != 304) {
                        current = connection.getHeaderField("Location") ?: return ""
                        return@repeat
                    }
                    if (code != HttpURLConnection.HTTP_OK) return ""
                    val bytes = connection.inputStream.use { readBounded(it, SheetReply.MAX_BYTES) }
                    return if (bytes.size > SheetReply.MAX_BYTES) "" else String(bytes, Charsets.UTF_8)
                } finally {
                    connection.disconnect()
                }
            } catch (_: java.io.IOException) {
                return ""
            } catch (_: SecurityException) {
                return ""
            }
        }
        return ""
    }

    /** Blocking call to the user's AI provider. Never throws; the result says what happened. */
    fun probe(endpoint: String, key: String, body: String): AiReply.Probe {
        if (!WebReply.validUrl(endpoint)) return AiReply.Probe(null, null)
        return try {
            val connection = URL(endpoint.trim()).openConnection() as? HttpURLConnection ?: return AiReply.Probe(null, null)
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = AI_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                AiReply.headers(endpoint, key).forEach { (name, value) -> connection.setRequestProperty(name, value) }
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) return AiReply.Probe(code, null)
                val bytes = connection.inputStream.use { readBounded(it, AiReply.MAX_RESPONSE_BYTES) }
                AiReply.Probe(code, if (bytes.size > AiReply.MAX_RESPONSE_BYTES) null else AiReply.parse(String(bytes, Charsets.UTF_8), endpoint))
            } finally {
                connection.disconnect()
            }
        } catch (_: java.io.IOException) {
            AiReply.Probe(null, null)
        } catch (_: SecurityException) {
            AiReply.Probe(null, null)
        } catch (_: IllegalArgumentException) {
            AiReply.Probe(null, null)
        }
    }

    /** The reply text, or null on any failure, redirect or odd answer. */
    fun ask(endpoint: String, key: String, body: String): String? = probe(endpoint, key, body).text

    private fun readBounded(input: java.io.InputStream, limit: Int = WebReply.MAX_RESPONSE_BYTES): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(2048)
        while (out.size() <= limit) {
            val count = input.read(buffer)
            if (count < 0) break
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}
