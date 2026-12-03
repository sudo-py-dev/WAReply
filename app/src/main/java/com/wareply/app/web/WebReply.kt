// Web reply: the rule sends the message to the user's own address and uses the answer as the reply.
// This file is pure logic. The network call lives in WebClient and exists only in builds with internet.
package com.wareply.app.web

import com.wareply.app.rules.Rule
import java.net.URI
import java.net.URISyntaxException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

object WebReply {
    const val MAX_URL = 512
    const val MAX_RESPONSE_BYTES = 16 * 1024

    /** Only https addresses with a host and no embedded password are accepted. */
    fun validUrl(value: String): Boolean {
        val text = value.trim()
        if (text.isEmpty() || text.length > MAX_URL || text.any { it.isWhitespace() || it.isISOControl() }) return false
        return try {
            val uri = URI(text)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.userInfo == null
        } catch (_: URISyntaxException) {
            false
        }
    }

    /** What the user's address receives. Contains the message and who sent it, nothing else. */
    fun payload(message: String, sender: String?, group: String?, number: String?, timeMillis: Long): String =
        buildJsonObject {
            put("message", message.take(Rule.MAX_MESSAGE))
            put("sender", sender.orEmpty())
            put("group", group.orEmpty())
            put("number", number.orEmpty())
            put("time", timeMillis)
        }.toString()

    /**
     * Reads the answer: `{"reply": "text"}` or `{"replies": ["a", "b"]}`. Blank texts are dropped,
     * long ones cut, and at most [Rule.MAX_REPLIES] are kept. Anything else gives an empty list.
     */
    fun parse(body: String): List<String> {
        if (body.length > MAX_RESPONSE_BYTES) return emptyList()
        val root: JsonElement = try {
            Json.parseToJsonElement(body)
        } catch (_: IllegalArgumentException) {
            return emptyList()
        }
        if (root !is JsonObject) return emptyList()
        val texts = when (val replies = root["replies"]) {
            is JsonArray -> replies.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.contentOrNull }
            else -> listOfNotNull((root["reply"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull)
        }
        return texts.map { it.trim() }.filter { it.isNotEmpty() }.take(Rule.MAX_REPLIES).map { it.take(Rule.MAX_REPLY) }
    }

    /** The web answer when there is one, otherwise the rule's own replies so a down server never means silence. */
    fun choose(web: List<String>, fallback: List<String>): List<String> = web.ifEmpty { fallback }
}
