// An AI key is bound to the HTTPS origin it was entered for.
package com.wareply.app.web

import java.net.URI

object AiKeyBinding {
    /** The host an address points to, in lower case, or "" when it has none. */
    fun hostOf(endpoint: String): String = AiProvider.host(endpoint).orEmpty()

    internal fun originKey(endpoint: String): String {
        val uri = runCatching { URI(endpoint.trim()) }.getOrNull() ?: return ""
        val host = hostOf(endpoint)
        if (!uri.scheme.equals("https", ignoreCase = true) || host.isEmpty()) return ""
        return when (uri.port) {
            -1, 443 -> host
            in 1..65535 -> "$host:${uri.port}"
            else -> ""
        }
    }

    /** Whether the saved origin binding allows the key to go to [endpoint]. */
    fun usable(boundHost: String?, endpoint: String): Boolean {
        val host = originKey(endpoint)
        return host.isNotEmpty() && boundHost != null && boundHost == host
    }

    /** Whether changing from [old] to [new] crosses an origin boundary. */
    fun dropsKey(old: String, new: String): Boolean = originKey(old) != originKey(new)
}
