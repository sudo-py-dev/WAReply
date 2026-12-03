// Commands that other automation apps can send to switch auto-reply on or off.
package com.wareply.app.automation

import java.security.MessageDigest

enum class Command { ENABLE, DISABLE, TOGGLE }

object Automation {
    const val ACTION_ENABLE = "com.wareply.app.action.ENABLE"
    const val ACTION_DISABLE = "com.wareply.app.action.DISABLE"
    const val ACTION_TOGGLE = "com.wareply.app.action.TOGGLE"
    const val EXTRA_TOKEN = "token"

    /**
     * Returns the command to run, or null when the broadcast must be ignored: the feature is off,
     * no token is set, the token is missing or wrong, or the action is unknown.
     */
    fun parse(action: String?, token: String?, expected: String, allowed: Boolean): Command? {
        if (!allowed || token == null || token.length != expected.length || expected.isBlank()) return null
        val same = MessageDigest.isEqual(token.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))
        if (!same) return null
        return when (action) {
            ACTION_ENABLE -> Command.ENABLE
            ACTION_DISABLE -> Command.DISABLE
            ACTION_TOGGLE -> Command.TOGGLE
            else -> null
        }
    }

    fun apply(current: Boolean, command: Command): Boolean = when (command) {
        Command.ENABLE -> true
        Command.DISABLE -> false
        Command.TOGGLE -> !current
    }

    /** A random token as hex, made from [bytes] supplied by a secure random source. */
    fun tokenFrom(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
