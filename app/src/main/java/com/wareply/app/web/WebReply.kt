// Web reply: the rule sends the message to the user's own address and uses the answer as the reply.
// This file is pure logic. The network call lives in WebClient and exists only in builds with internet.
package com.wareply.app.web

import com.wareply.app.rules.Rule
import com.wareply.app.rules.boundedRuleJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.net.URI
import java.net.URISyntaxException

object WebReply {
    const val MAX_URL = 512
    const val MAX_RESPONSE_BYTES = 16 * 1024

    internal fun cleanReply(text: String): String? {
        if (text.any { it.isISOControl() && it !in "\t\r\n" }) return null
        return text.trim().take(Rule.MAX_REPLY).takeIf { it.isNotEmpty() }
    }

    /** Only https addresses with a host and no embedded password are accepted. */
    fun validUrl(value: String): Boolean {
        val text = value.trim()
        if (text.isEmpty() || text.length > MAX_URL || text.any { it.isWhitespace() || it.isISOControl() }) return false
        return try {
            val uri = URI(text)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() &&
                uri.userInfo == null && (uri.port == -1 || uri.port in 1..65535)
        } catch (_: URISyntaxException) {
            false
        }
    }

    /** What the user's address receives. Contains the message and who sent it, nothing else. */
    fun payload(message: String, sender: String?, group: String?, number: String?, timeMillis: Long, rule: String = ""): String =
        buildJsonObject {
            put("message", message.take(Rule.MAX_MESSAGE))
            put("sender", sender.orEmpty().take(Rule.MAX_NAME_ENTRY))
            put("group", group.orEmpty().take(Rule.MAX_NAME_ENTRY))
            put("isGroup", group != null)
            put("number", number.orEmpty().take(Rule.MAX_NAME_ENTRY))
            put("rule", rule.take(Rule.MAX_NAME))
            put("time", timeMillis)
        }.toString()

    /** One line of the reply log the user's own address receives after a reply was sent. */
    fun logPayload(
        message: String,
        reply: String,
        sender: String?,
        group: String?,
        number: String?,
        rule: String,
        timeMillis: Long,
    ): String =
        buildJsonObject {
            put("message", message.take(Rule.MAX_MESSAGE))
            put("reply", reply.take(Rule.MAX_REPLY))
            put("sender", sender.orEmpty().take(Rule.MAX_NAME_ENTRY))
            put("group", group.orEmpty().take(Rule.MAX_NAME_ENTRY))
            put("isGroup", group != null)
            put("number", number.orEmpty().take(Rule.MAX_NAME_ENTRY))
            put("rule", rule.take(Rule.MAX_NAME))
            put("time", timeMillis)
        }.toString()

    const val MAX_HEADERS_TEXT = 1024
    private const val MAX_HEADERS = 10
    private const val MAX_HEADER_VALUE = 512
    private val HEADER_NAME = Regex("[A-Za-z0-9!#$%&'*+.^_`|~-]{1,64}")

    /** Set by the connection itself; a rule must not change them. */
    private val RESERVED = setOf("host", "content-length", "content-type", "transfer-encoding", "connection", "expect")

    /**
     * Extra request headers, one "Name: value" per line, such as an API token for the user's
     * server. Null when any line is malformed, so a typo never sends half the headers.
     */
    fun headers(text: String): List<Pair<String, String>>? {
        if (text.length > MAX_HEADERS_TEXT) return null
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size > MAX_HEADERS) return null
        return lines.map { line ->
            val name = line.substringBefore(':', "").trim()
            val value = line.substringAfter(':', "").trim()
            if (!HEADER_NAME.matches(name) || name.lowercase() in RESERVED) return null
            if (value.isEmpty() || value.length > MAX_HEADER_VALUE || value.any { it.isISOControl() }) return null
            name to value
        }
    }

    /**
     * Reads the answer: `{"reply": "text"}` or `{"replies": ["a", "b"]}`. Blank texts are dropped,
     * long ones cut, and at most [Rule.MAX_REPLIES] are kept. Anything else gives an empty list.
     */
    fun parse(body: String): List<String> {
        if (!boundedRuleJson(body, MAX_RESPONSE_BYTES)) return emptyList()
        val root: JsonElement = try {
            Json.parseToJsonElement(body)
        } catch (_: IllegalArgumentException) {
            return emptyList()
        }
        if (root !is JsonObject) return emptyList()
        fun text(element: JsonElement?): String? = when (element) {
            is JsonPrimitive -> element.takeIf { it.isString }?.contentOrNull

            // A server may also answer {"replies": [{"message": "..."}]}.
            is JsonObject -> text(element["message"]) ?: text(element["reply"])

            else -> null
        }
        val texts = when (val replies = root["replies"]) {
            is JsonArray -> replies.mapNotNull { text(it) }
            else -> listOfNotNull(text(root["reply"]))
        }
        return texts.asSequence().mapNotNull(::cleanReply).take(Rule.MAX_REPLIES).toList()
    }

    /** The web answer when there is one, otherwise the rule's own replies so a down server never means silence. */
    fun choose(web: List<String>, fallback: List<String>): List<String> = web.ifEmpty { fallback }

    /** Where an online reply comes from. A rule can fill several; the editor shows one at a time. */
    enum class Source {
        WEB,
        AI,
        SHEET,
        DIALOGFLOW,
        ;

        fun hasSettings(rule: Rule): Boolean = when (this) {
            WEB -> rule.webUrl.isNotBlank() || rule.webHeaders.isNotBlank()
            AI -> rule.aiPrompt.isNotBlank()
            SHEET -> rule.sheetUrl.isNotBlank()
            DIALOGFLOW -> rule.dialogflow
        }

        fun removeFrom(rule: Rule): Rule = when (this) {
            WEB -> rule.copy(webUrl = "", webHeaders = "")
            AI -> rule.copy(aiPrompt = "")
            SHEET -> rule.copy(sheetUrl = "")
            DIALOGFLOW -> rule.copy(dialogflow = false)
        }
    }

    /** Return to written replies without changing the rule's triggers, messages or reply mode. */
    fun writtenOnly(rule: Rule): Rule = rule.copy(webUrl = "", webHeaders = "", aiPrompt = "", sheetUrl = "", dialogflow = false)

    /** The source to show first: the first one the rule already uses, or the web server for a new rule. */
    fun firstSource(rule: Rule): Source = when {
        rule.webUrl.isNotBlank() -> Source.WEB
        rule.aiPrompt.isNotBlank() -> Source.AI
        rule.sheetUrl.isNotBlank() -> Source.SHEET
        rule.dialogflow -> Source.DIALOGFLOW
        else -> Source.WEB
    }

    /** What the Test button found. */
    enum class Check { BAD_ADDRESS, BAD_HEADERS, OFFLINE, REJECTED, NOT_FOUND, LIMIT, SERVER, NO_ANSWER, OK }

    /** A problem found before any request is sent, or null when the settings look usable. */
    fun precheck(url: String, headersText: String): Check? = when {
        !validUrl(url) -> Check.BAD_ADDRESS
        headers(headersText) == null -> Check.BAD_HEADERS
        else -> null
    }

    /** Why a test call failed, in terms the user can act on, from the status code and the replies it contained. */
    fun diagnose(code: Int?, answer: List<String>): Check = when {
        code == null -> Check.OFFLINE
        code == 401 || code == 403 -> Check.REJECTED
        code == 404 || code == 410 -> Check.NOT_FOUND
        code == 429 -> Check.LIMIT
        code >= 500 -> Check.SERVER
        else -> verdict(answer)
    }

    /** The outcome of a test call, given the replies the server returned. */
    fun verdict(answer: List<String>): Check = if (answer.isEmpty()) Check.NO_ANSWER else Check.OK
}
