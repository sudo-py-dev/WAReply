// The models a provider says a key can use, so the user can pick one instead of typing its name.
// Every step is bounded: the answer is size-capped, the ids are checked and the list is short.
package com.wareply.app.web

import com.wareply.app.rules.boundedJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object AiModels {
    const val MAX_MODELS = 100
    const val MAX_RESPONSE_BYTES = 1024 * 1024
    private const val MAX_DEPTH = 8
    private const val MAX_SEPARATORS = 200_000
    private val ID = Regex("""[A-Za-z0-9][A-Za-z0-9._:/-]*""")

    /** Names that are not for chat, such as embeddings, speech and images. */
    private val OTHER_KINDS = listOf("embed", "whisper", "tts", "moderation", "dall-e", "image", "audio", "transcribe", "realtime", "guard")

    /** What a lookup found: the model names, and whether the provider could not be asked or answered oddly. */
    class Listing(val models: List<String>, val failed: Boolean)

    /** True when [name] can be a model id: the shape [parse] keeps. */
    fun validId(name: String): Boolean = name.length <= AiReply.MAX_MODEL && ID.matches(name)

    /** Blocking. Asks the provider's model list with the user's own key. Never throws and never keeps the key. */
    fun list(endpoint: String, key: String): Listing {
        if (!AiReply.validKey(key)) return Listing(emptyList(), true)
        val address = AiProvider.modelsUrl(endpoint) ?: return Listing(emptyList(), true)
        val target = try {
            java.net.URL(address)
        } catch (_: java.net.MalformedURLException) {
            return Listing(emptyList(), true)
        }
        val result = HttpCore.exchange(
            target, null, AiReply.headers(endpoint, key),
            maxBytes = MAX_RESPONSE_BYTES, readMs = 8_000, totalMs = 10_000,
        )
        val bytes = result.body ?: return Listing(emptyList(), true)
        val models = parse(HttpCore.decode(bytes, result.contentType))
        return Listing(models, models.isEmpty())
    }

    /** The usable chat model names in a list answer, cleaned, without repeats and at most [MAX_MODELS]. Empty on anything odd. */
    fun parse(body: String): List<String> {
        if (!boundedJson(body, MAX_RESPONSE_BYTES, MAX_DEPTH, MAX_SEPARATORS)) return emptyList()
        val root = try {
            Json.parseToJsonElement(body) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        } ?: return emptyList()
        val items = (root["data"] as? JsonArray) ?: (root["models"] as? JsonArray) ?: return emptyList()
        return items.asSequence()
            .mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.takeIf { id -> id.isString }?.contentOrNull }
            .map { it.trim().removePrefix("models/") }
            .filter { it.length <= AiReply.MAX_MODEL && ID.matches(it) && OTHER_KINDS.none { kind -> kind in it.lowercase() } }
            .distinct()
            .sorted()
            .take(MAX_MODELS)
            .toList()
    }
}
