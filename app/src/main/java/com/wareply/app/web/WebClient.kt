// Calls the user's own addresses. Only builds with the INTERNET permission may call this. The checks
// (https only, size, time) live in WebReply and HttpCore; this file only joins them to each feature.
package com.wareply.app.web

import java.net.MalformedURLException
import java.net.URL

internal object WebClient {
    private const val AI_READ_MS = 20_000
    private const val AI_TOTAL_MS = 30_000L

    /** Writing a set of rules as JSON takes a model far longer than one chat reply. */
    private const val DRAFT_READ_MS = 60_000
    private const val DRAFT_TOTAL_MS = 90_000L

    private fun urlOf(text: String): URL? =
        try { URL(text.trim()) } catch (_: MalformedURLException) { null }

    /** What the web server answered, for a test: the status and the replies it contained. */
    class WebAnswer(val code: Int?, val replies: List<String>)

    /** Blocking. The status and parsed replies. Replies are empty on any failure, redirect or odd answer. */
    fun fetchAnswer(
        url: String,
        payload: String,
        headers: List<Pair<String, String>> = emptyList(),
        allowed: () -> Boolean = { true },
    ): WebAnswer {
        if (!WebReply.validUrl(url)) return WebAnswer(null, emptyList())
        val target = urlOf(url) ?: return WebAnswer(null, emptyList())
        return answerFrom(target, payload, headers, allowed)
    }

    /** The request and answer handling after the address was accepted. Tests call it with a local address. */
    internal fun answerFrom(
        target: URL,
        payload: String,
        headers: List<Pair<String, String>>,
        allowed: () -> Boolean = { true },
    ): WebAnswer {
        val result = HttpCore.exchange(target, payload.toByteArray(Charsets.UTF_8), headers, allowed = allowed)
        val body = result.body ?: return WebAnswer(result.code, emptyList())
        return WebAnswer(result.code, WebReply.parse(HttpCore.decode(body, result.contentType)))
    }

    /** Blocking. Returns the parsed replies, or an empty list on any failure, redirect or odd answer. */
    fun fetch(url: String, payload: String, headers: List<Pair<String, String>>, allowed: () -> Boolean): List<String> =
        fetchAnswer(url, payload, headers, allowed).replies

    /** Blocking POST whose answer is ignored, for the reply log. Fails quietly. */
    fun post(url: String, payload: String) {
        if (!WebReply.validUrl(url)) return
        val target = urlOf(url) ?: return
        HttpCore.exchange(target, payload.toByteArray(Charsets.UTF_8), maxBytes = 1024)
    }

    /** The sheet download with its last HTTP status, so a test can tell an unreachable sheet from an empty one. */
    class SheetAnswer(val code: Int?, val body: String?)

    /** Blocking GET of a published sheet. Follows up to 3 redirects, only to Google hosts. Empty on any failure. */
    fun download(url: String): String = downloadSheet(url).body.orEmpty()

    /**
     * Blocking GET of a published sheet that keeps the last status. The body is null when nothing
     * usable came back: no answer, a failed redirect, an error status or a page instead of a CSV.
     */
    fun downloadSheet(url: String): SheetAnswer {
        var current = SheetReply.csvUrl(url)
        var lastCode: Int? = null
        repeat(4) {
            if (!SheetReply.validUrl(current) && it == 0) return SheetAnswer(null, null)
            if (it > 0 && !SheetReply.redirectAllowed(current)) return SheetAnswer(null, null)
            val target = urlOf(current) ?: return SheetAnswer(null, null)
            val result = HttpCore.exchange(target, null, maxBytes = SheetReply.MAX_BYTES)
            val code = result.code ?: return SheetAnswer(null, null)
            if (code in 301..308 && code != 304) {
                lastCode = code
                current = result.location ?: return SheetAnswer(code, null)
                return@repeat
            }
            val body = result.body ?: return SheetAnswer(code, null)
            val mediaType = result.contentType?.substringBefore(';')?.trim()
            if (mediaType.equals("text/html", ignoreCase = true) ||
                mediaType.equals("application/xhtml+xml", ignoreCase = true)
            ) {
                return SheetAnswer(code, null)
            }
            if (code !in 200..299) return SheetAnswer(code, null)
            return SheetAnswer(code, HttpCore.decode(body, result.contentType))
        }
        return SheetAnswer(lastCode, null)
    }

    /** Blocking call to the user's AI provider. Never throws; the result says what happened. */
    fun probe(endpoint: String, key: String, body: String, allowed: () -> Boolean = { true }): AiReply.Probe {
        if (!AiReply.validKey(key)) return AiReply.Probe(null, null, invalidKey = true)
        if (!WebReply.validUrl(endpoint)) return AiReply.Probe(null, null)
        val target = urlOf(endpoint) ?: return AiReply.Probe(null, null)
        val result = HttpCore.exchange(
            target, body.toByteArray(Charsets.UTF_8), AiReply.headers(endpoint, key),
            maxBytes = AiReply.MAX_RESPONSE_BYTES, readMs = AI_READ_MS, totalMs = AI_TOTAL_MS,
            allowed = allowed,
        )
        val bytes = result.body
        return AiReply.Probe(result.code, bytes?.let { AiReply.parse(HttpCore.decode(it, result.contentType), endpoint) })
    }

    /** The reply text, or null on any failure, redirect or odd answer. */
    fun ask(endpoint: String, key: String, body: String, allowed: () -> Boolean): String? = probe(endpoint, key, body, allowed).text

    /** A raw answer: the HTTP status (null when there was no answer at all) and the decoded body as it came. */
    class RawAnswer(val code: Int?, val body: String?, internal val invalidKey: Boolean = false)

    /**
     * Blocking call to the user's AI provider that keeps the body as it came, for answers that are
     * JSON rather than a chat reply, with the longer wait a whole set of rules needs. Never throws.
     */
    fun probeRaw(endpoint: String, key: String, body: String): RawAnswer {
        if (!AiReply.validKey(key)) return RawAnswer(null, null, invalidKey = true)
        if (!WebReply.validUrl(endpoint)) return RawAnswer(null, null)
        val target = urlOf(endpoint) ?: return RawAnswer(null, null)
        val result = HttpCore.exchange(
            target, body.toByteArray(Charsets.UTF_8), AiReply.headers(endpoint, key),
            maxBytes = AiReply.MAX_RESPONSE_BYTES, readMs = DRAFT_READ_MS, totalMs = DRAFT_TOTAL_MS,
        )
        return RawAnswer(result.code, result.body?.let { HttpCore.decode(it, result.contentType) })
    }
}
