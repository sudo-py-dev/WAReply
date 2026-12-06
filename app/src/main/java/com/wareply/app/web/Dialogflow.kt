// Dialogflow ES reply: a rule sends the incoming message to the user's own Dialogflow ES agent and
// answers with its text. Pure logic: the service account file, the signed sign-in request, the
// detect-intent request and the parsing of its answer. The network calls live in DialogflowClient.
// Only plain JDK crypto is used. The private key never leaves the phone except as a signature.
package com.wareply.app.web

import com.wareply.app.rules.boundedRuleJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

object Dialogflow {
    /** The sign-in address. Fixed here: a file that names another address is never believed. */
    const val TOKEN_URL = "https://oauth2.googleapis.com/token"
    const val API_HOST = "dialogflow.googleapis.com"
    const val SCOPE = "https://www.googleapis.com/auth/dialogflow"
    const val MAX_FILE = 8 * 1024
    const val MAX_TEXT = 256
    const val MAX_RESPONSE_BYTES = 64 * 1024
    const val DEFAULT_LANGUAGE = "en"
    const val TOKEN_LIFETIME_SECONDS = 3600L

    /** What is needed from a service account file, and nothing else. */
    class Account(val email: String, val privateKey: String, val projectId: String) {
        /** Never printed: a stray log line or crash report must not carry the key. */
        override fun toString() = "Account(project=$projectId)"
    }

    private val EMAIL = Regex("^[A-Za-z0-9._%+-]{1,100}@[A-Za-z0-9.-]{1,100}$")
    private val PROJECT = Regex("^[a-z][a-z0-9-]{4,28}[a-z0-9]$")
    private val LANGUAGE = Regex("^[a-z]{2,3}(-[A-Za-z0-9]{2,8})?$")

    fun validLanguage(code: String): Boolean = LANGUAGE.matches(code.trim())

    /** The account in a downloaded service account key file, or null when it is not a usable one. */
    fun parseAccount(text: String): Account? {
        if (text.length > MAX_FILE || !boundedRuleJson(text, MAX_FILE)) return null
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        fun field(name: String) = (root[name] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
        if (field("type") != "service_account") return null
        val email = field("client_email")?.takeIf { EMAIL.matches(it) } ?: return null
        val project = field("project_id")?.takeIf { PROJECT.matches(it) } ?: return null
        val key = field("private_key")?.takeIf { key(it) != null } ?: return null
        return Account(email, key, project)
    }

    /** The account as one short text for sealed storage. */
    fun encode(account: Account): String = buildJsonObject {
        put("client_email", account.email)
        put("private_key", account.privateKey)
        put("project_id", account.projectId)
        put("type", "service_account")
    }.toString()

    private fun key(pem: String): PrivateKey? =
        try {
            val body = pem.replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "")
            if (body.length == pem.length) {
                null
            } else {
                val der = Base64.getMimeDecoder().decode(body.filterNot(Char::isWhitespace))
                java.security.KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der))
            }
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun b64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    /** The signed assertion Google exchanges for an access token. Null when the key cannot sign. */
    fun assertion(account: Account, nowSeconds: Long): String? {
        val header = b64("""{"alg":"RS256","typ":"JWT"}""".toByteArray())
        val claims = buildJsonObject {
            put("iss", account.email)
            put("scope", SCOPE)
            put("aud", TOKEN_URL)
            put("iat", nowSeconds)
            put("exp", nowSeconds + TOKEN_LIFETIME_SECONDS)
        }
        val signed = header + "." + b64(claims.toString().toByteArray())
        val private = key(account.privateKey) ?: return null
        return try {
            val signature = Signature.getInstance("SHA256withRSA").run {
                initSign(private)
                update(signed.toByteArray())
                sign()
            }
            signed + "." + b64(signature)
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    /** The form body of the sign-in request. The assertion is URL safe already. */
    fun tokenRequest(assertion: String): String =
        "grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=$assertion"

    /** An access token and how long it lasts, from the sign-in answer. Null for anything odd. */
    fun parseToken(body: String): Pair<String, Long>? {
        if (!boundedRuleJson(body, MAX_RESPONSE_BYTES)) return null
        val root = try {
            Json.parseToJsonElement(body) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        val token = (root["access_token"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            ?.takeIf { it.length in 1..4096 && it.all { char -> char in '!'..'~' } } ?: return null
        val seconds = (root["expires_in"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: TOKEN_LIFETIME_SECONDS
        return token to seconds.coerceIn(60L, TOKEN_LIFETIME_SECONDS)
    }

    /** A session for one chat. Hashed, so the chat name or number is never sent. 34 characters, under the 36 allowed. */
    fun sessionId(chatKey: String): String =
        "wa" + MessageDigest.getInstance("SHA-256").digest(chatKey.toByteArray()).take(16).joinToString("") { "%02x".format(it) }

    fun detectUrl(account: Account, sessionId: String): String =
        "https://$API_HOST/v2/projects/${account.projectId}/agent/sessions/$sessionId:detectIntent"

    /** The question, cut to the 256 characters Dialogflow accepts without splitting a character. */
    fun requestBody(message: String, language: String): String {
        val text = message.trim().let { it.substring(0, it.offsetByCodePoints(0, minOf(MAX_TEXT, it.codePointCount(0, it.length)))) }
        return buildJsonObject {
            put(
                "queryInput",
                buildJsonObject {
                    put("text", buildJsonObject { put("text", text); put("languageCode", language.trim().ifEmpty { DEFAULT_LANGUAGE }) })
                },
            )
        }.toString()
    }

    /** The agent's answer text. A blank or missing one gives null, so the rule's own replies are used. */
    fun parseAnswer(body: String): String? {
        if (!boundedRuleJson(body, MAX_RESPONSE_BYTES)) return null
        val root = try {
            Json.parseToJsonElement(body) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        val result = root["queryResult"] as? JsonObject ?: return null
        val text = (result["fulfillmentText"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull ?: return null
        return WebReply.cleanReply(text)
    }

    /** What a call returned: the HTTP status (null when there was no answer at all) and the answer text. */
    class Probe(val code: Int?, val text: String?, internal val signInFailed: Boolean = false)

    enum class Problem { FILE, ACCESS, AGENT, LIMIT, SERVER, OFFLINE, ANSWER }

    /** Why a call failed, in terms the user can act on. Null when it worked. */
    fun problem(probe: Probe): Problem? = when {
        probe.signInFailed -> Problem.FILE
        probe.code == null -> Problem.OFFLINE
        probe.code == 200 -> if (probe.text == null) Problem.ANSWER else null
        probe.code == 401 || probe.code == 403 -> Problem.ACCESS
        probe.code == 400 || probe.code == 404 -> Problem.AGENT
        probe.code == 429 -> Problem.LIMIT
        else -> Problem.SERVER
    }
}
