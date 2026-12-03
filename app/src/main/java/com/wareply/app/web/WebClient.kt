// Sends one message to the user's own address. Only builds with the INTERNET permission may call this.
package com.wareply.app.web

import java.net.HttpURLConnection
import java.net.URL

internal object WebClient {
    private const val TIMEOUT_MS = 8_000

    /** Blocking. Returns the parsed replies, or an empty list on any failure, redirect or odd answer. */
    fun fetch(url: String, payload: String): List<String> {
        if (!WebReply.validUrl(url)) return emptyList()
        return try {
            val connection = URL(url.trim()).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.doOutput = true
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

    private fun readBounded(input: java.io.InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(2048)
        while (out.size() <= WebReply.MAX_RESPONSE_BYTES) {
            val count = input.read(buffer)
            if (count < 0) break
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}
