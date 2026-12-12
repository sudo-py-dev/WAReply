// The network side of Dialogflow replies: sign in with the user's service account, then ask the
// user's agent. Only two fixed Google hosts are ever called. The access token lives in memory for
// less than an hour and is never stored or logged.
package com.wareply.app.web

import java.net.URL

/** What the reply needs from Settings: the account and the language of the questions. */
internal class DialogflowConfig(val account: Dialogflow.Account, val language: String) {
    fun matches(other: DialogflowConfig?): Boolean =
        other != null && language == other.language && account.email == other.account.email &&
            account.projectId == other.account.projectId && account.privateKey == other.account.privateKey
}

internal object DialogflowClient {
    private const val READ_MS = 15_000
    private const val TOTAL_MS = 25_000L
    private const val EARLY_SECONDS = 120L
    private val FORM = listOf("Content-Type" to "application/x-www-form-urlencoded")

    private class Token(val email: String, val value: String, val untilSeconds: Long)

    private val lock = Any()
    private var cached: Token? = null

    /** The cached token for [account], or a fresh one. Null when sign-in fails. */
    private fun token(account: Dialogflow.Account, nowSeconds: Long): String? {
        synchronized(lock) {
            cached?.takeIf { it.email == account.email && it.untilSeconds - EARLY_SECONDS > nowSeconds }?.let { return it.value }
        }
        val assertion = Dialogflow.assertion(account, nowSeconds) ?: return null
        val result = HttpCore.exchange(
            URL(Dialogflow.TOKEN_URL), Dialogflow.tokenRequest(assertion).toByteArray(), FORM,
            maxBytes = Dialogflow.MAX_RESPONSE_BYTES, readMs = READ_MS, totalMs = TOTAL_MS,
        )
        val (value, seconds) = result.body?.let { Dialogflow.parseToken(HttpCore.decode(it, result.contentType)) } ?: return null
        synchronized(lock) { cached = Token(account.email, value, nowSeconds + seconds) }
        return value
    }

    /** Forget the token, for example when the user removes the account. */
    fun forget() = synchronized(lock) { cached = null }

    /** Blocking. Asks the agent. Never throws; the probe says what happened. */
    fun probe(config: DialogflowConfig, chatKey: String, message: String, allowed: () -> Boolean = { true }): Dialogflow.Probe {
        if (!allowed()) return Dialogflow.Probe(null, null, signInFailed = true)
        val now = System.currentTimeMillis() / 1000
        val bearer = token(config.account, now) ?: return Dialogflow.Probe(null, null, signInFailed = true)
        if (!allowed()) return Dialogflow.Probe(null, null)
        val url = URL(Dialogflow.detectUrl(config.account, Dialogflow.sessionId(chatKey)))
        val result = HttpCore.exchange(
            url, Dialogflow.requestBody(message, config.language).toByteArray(), listOf("Authorization" to "Bearer $bearer"),
            maxBytes = Dialogflow.MAX_RESPONSE_BYTES, readMs = READ_MS, totalMs = TOTAL_MS,
            allowed = allowed,
        )
        // An expired or revoked token is dropped, so the next call signs in again.
        if (result.code == 401) forget()
        return Dialogflow.Probe(result.code, result.body?.let { Dialogflow.parseAnswer(HttpCore.decode(it, result.contentType)) })
    }

    /** The reply text, or null on any failure. */
    fun ask(config: DialogflowConfig, chatKey: String, message: String, allowed: () -> Boolean): String? =
        probe(config, chatKey, message, allowed).text
}
