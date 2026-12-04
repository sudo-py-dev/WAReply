// An AI key is bound to the host it was entered for. It is never sent anywhere else.
package com.wareply.app.web

object AiKeyBinding {
    /** The host an address points to, in lower case, or "" when it has none. */
    fun hostOf(endpoint: String): String = AiProvider.host(endpoint).orEmpty()

    /** Whether a key bound to [boundHost] may be sent to [endpoint]. A key with no recorded host is not usable. */
    fun usable(boundHost: String?, endpoint: String): Boolean {
        val host = hostOf(endpoint)
        return host.isNotEmpty() && boundHost != null && boundHost == host
    }

    /** Whether changing the address from [old] to [new] must drop the saved key. */
    fun dropsKey(old: String, new: String): Boolean = hostOf(old) != hostOf(new)
}
