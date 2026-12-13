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

internal class DialogflowTokens {
    private class Token(val account: Dialogflow.Account, val value: String, val untilSeconds: Long)

    private var cached: Token? = null
    private var generation = 0L

    @Synchronized
    fun generation(): Long = generation

    @Synchronized
    fun find(account: Dialogflow.Account, version: Long, now: Long): String? =
        cached?.takeIf {
            version == generation && it.account.email == account.email && it.account.privateKey == account.privateKey &&
                it.account.projectId == account.projectId && it.untilSeconds - EARLY_SECONDS > now
        }?.value

    @Synchronized
    fun save(account: Dialogflow.Account, version: Long, value: String, untilSeconds: Long): Boolean {
        if (version != generation) return false
        cached = Token(account, value, untilSeconds)
        return true
    }

    @Synchronized
    fun forget() {
        generation++
        cached = null
    }

    @Synchronized
    fun reject(version: Long, bearer: String) {
        if (version == generation && cached?.value == bearer) cached = null
    }

    private companion object {
        const val EARLY_SECONDS = 120L
    }
}

internal object DialogflowClient {
    private const val READ_MS = 15_000
    private const val TOTAL_MS = 25_000L
    private val FORM = listOf("Content-Type" to "application/x-www-form-urlencoded")

    private val tokens = DialogflowTokens()

    /** The cached token for [account], or a fresh one. Null when sign-in fails. */
    private fun token(account: Dialogflow.Account, version: Long, nowSeconds: Long, current: () -> Boolean): String? {
        tokens.find(account, version, nowSeconds)?.let { return it }
        val assertion = Dialogflow.assertion(account, nowSeconds) ?: return null
        val result = HttpCore.exchange(
            URL(Dialogflow.TOKEN_URL), Dialogflow.tokenRequest(assertion).toByteArray(), FORM,
            maxBytes = Dialogflow.MAX_RESPONSE_BYTES, readMs = READ_MS, totalMs = TOTAL_MS,
            allowed = current,
        )
        val (value, seconds) = result.body?.let { Dialogflow.parseToken(HttpCore.decode(it, result.contentType)) } ?: return null
        return value.takeIf { tokens.save(account, version, value, nowSeconds + seconds) }
    }

    /** Forget the token, for example when the user removes the account. */
    fun forget() = tokens.forget()

    /** Blocking. Asks the agent. Never throws; the probe says what happened. */
    fun probe(config: DialogflowConfig, chatKey: String, message: String, allowed: () -> Boolean = { true }): Dialogflow.Probe {
        val version = tokens.generation()
        val current = { tokens.generation() == version && allowed() }
        if (!current()) return Dialogflow.Probe(null, null, signInFailed = true)
        val now = System.currentTimeMillis() / 1000
        val bearer = token(config.account, version, now, current) ?: return Dialogflow.Probe(null, null, signInFailed = true)
        if (!current()) return Dialogflow.Probe(null, null)
        val url = URL(Dialogflow.detectUrl(config.account, Dialogflow.sessionId(chatKey)))
        val result = HttpCore.exchange(
            url, Dialogflow.requestBody(message, config.language).toByteArray(), listOf("Authorization" to "Bearer $bearer"),
            maxBytes = Dialogflow.MAX_RESPONSE_BYTES, readMs = READ_MS, totalMs = TOTAL_MS,
            allowed = current,
        )
        // An expired or revoked token is dropped, so the next call signs in again.
        if (result.code == 401) tokens.reject(version, bearer)
        return Dialogflow.Probe(result.code, result.body?.let { Dialogflow.parseAnswer(HttpCore.decode(it, result.contentType)) })
    }

    /** The reply text, or null on any failure. */
    fun ask(config: DialogflowConfig, chatKey: String, message: String, allowed: () -> Boolean): String? =
        probe(config, chatKey, message, allowed).text
}
