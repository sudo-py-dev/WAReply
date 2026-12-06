// The AI companies WAReply can talk to, with the address and a starting model for each. Model names
// change often, so the model stays editable and "Test" tells the user when one is not accepted.
package com.wareply.app.web

import java.net.URI
import java.net.URISyntaxException

enum class AiProtocol { OPENAI, ANTHROPIC }

enum class AiProvider(val title: String, val endpoint: String, val model: String, val protocol: AiProtocol, val host: String) {
    OPENAI("OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-6-luna", AiProtocol.OPENAI, "api.openai.com"),
    CLAUDE("Claude", "https://api.anthropic.com/v1/messages", "claude-haiku-5-5", AiProtocol.ANTHROPIC, "api.anthropic.com"),
    GEMINI(
        "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-3.5-flash-lite",
        AiProtocol.OPENAI, "generativelanguage.googleapis.com",
    ),
    GROQ("Groq", "https://api.groq.com/openai/v1/chat/completions", "openai/gpt-oss-20b", AiProtocol.OPENAI, "api.groq.com"),
    MISTRAL("Mistral", "https://api.mistral.ai/v1/chat/completions", "mistral-small-latest", AiProtocol.OPENAI, "api.mistral.ai"),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/chat/completions", "deepseek-flash", AiProtocol.OPENAI, "api.deepseek.com"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "", AiProtocol.OPENAI, "openrouter.ai"),

    /** Any other address. Whatever the user typed is kept. */
    CUSTOM("", "", "", AiProtocol.OPENAI, ""),
    ;

    companion object {
        /** The providers shown in the picker, in order. */
        val choices: List<AiProvider> get() = entries

        internal fun host(endpoint: String): String? =
            try {
                URI(endpoint.trim()).host?.lowercase()
            } catch (_: URISyntaxException) {
                null
            }

        private fun path(endpoint: String): String =
            try {
                URI(endpoint.trim()).path.orEmpty().trimEnd('/')
            } catch (_: URISyntaxException) {
                ""
            }

        /** The provider whose address this is, or [CUSTOM]. */
        fun detect(endpoint: String): AiProvider {
            val host = host(endpoint) ?: return CUSTOM
            return entries.firstOrNull { it != CUSTOM && it.host == host } ?: CUSTOM
        }

        /** How to talk to this address. Anthropic style for its own host and for any "/messages" address. */
        fun protocolOf(endpoint: String): AiProtocol =
            if (host(endpoint) == CLAUDE.host || path(endpoint).endsWith("/v1/messages")) AiProtocol.ANTHROPIC else AiProtocol.OPENAI

        /**
         * The address of the provider's model list, next to its chat address ("/chat/completions" or
         * "/messages" becomes "/models"). Null when the address is not a valid https one or has neither ending.
         */
        fun modelsUrl(endpoint: String): String? {
            val text = endpoint.trim()
            if (!WebReply.validUrl(text)) return null
            val uri = try {
                URI(text)
            } catch (_: URISyntaxException) {
                return null
            }
            val path = uri.path.orEmpty().trimEnd('/')
            val base = when {
                path.endsWith("/chat/completions") -> path.removeSuffix("/chat/completions")
                path.endsWith("/messages") -> path.removeSuffix("/messages")
                else -> return null
            }
            return URI(uri.scheme, uri.authority, "$base/models", null, null).toString()
        }

        /** OpenAI's newer models refuse the old token limit field. */
        fun usesCompletionTokens(endpoint: String): Boolean = host(endpoint) == OPENAI.host
    }
}
