// Plain facts the AI help sheets show: the page where each company hands out keys.
package com.wareply.app.web

object AiHelp {
    /** The company's page for creating a key, without the scheme, or null when there is no single page. */
    fun keyPage(provider: AiProvider): String? = when (provider) {
        AiProvider.OPENAI -> "platform.openai.com/api-keys"
        AiProvider.CLAUDE -> "platform.claude.com/settings/keys"
        AiProvider.GEMINI -> "aistudio.google.com/apikey"
        AiProvider.GROQ -> "console.groq.com/keys"
        AiProvider.MISTRAL -> "console.mistral.ai/api-keys"
        AiProvider.DEEPSEEK -> "platform.deepseek.com/api_keys"
        AiProvider.OPENROUTER -> "openrouter.ai/keys"
        AiProvider.CUSTOM -> null
    }

    /** The https address that opens [keyPage]. */
    fun keyUrl(provider: AiProvider): String? = keyPage(provider)?.let { "https://$it" }
}
