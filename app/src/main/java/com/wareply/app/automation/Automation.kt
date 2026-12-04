// Commands that other automation apps can send to switch auto-reply on or off.
package com.wareply.app.automation

import java.security.MessageDigest

enum class Command { ENABLE, DISABLE, TOGGLE }

/** Which app, if any, is told when a reply is sent. The broadcast goes to that one app only. */
enum class EventTarget(val packageName: String?) {
    OFF(null),
    TASKER("net.dinglisch.android.taskerm"),
    MACRODROID("com.arlosoft.macrodroid"),
}

/** What an event broadcast carries: where it goes, its action and its typed extras. */
data class EventSpec(val action: String, val packageName: String, val rule: String, val group: Boolean, val timeMillis: Long)

object Automation {
    const val ACTION_ENABLE = "com.wareply.app.action.ENABLE"
    const val ACTION_DISABLE = "com.wareply.app.action.DISABLE"
    const val ACTION_TOGGLE = "com.wareply.app.action.TOGGLE"
    const val EXTRA_TOKEN = "token"
    const val EVENT_REPLIED = "com.wareply.app.event.REPLIED"
    const val EXTRA_RULE = "rule"
    const val EXTRA_GROUP = "group"
    const val EXTRA_TIME = "time"
    private const val MAX_RULE_NAME = 60

    /**
     * The broadcast for a reply that was sent, or null when no app is chosen. It names the rule and
     * says whether the chat was a group, and when. It never carries a name, number or message text,
     * and it is addressed to the chosen app only, so no other app can read it.
     */
    fun replied(target: EventTarget, rule: String, group: Boolean, atMillis: Long): EventSpec? {
        val packageName = target.packageName ?: return null
        return EventSpec(EVENT_REPLIED, packageName, rule.take(MAX_RULE_NAME), group, atMillis)
    }

    /**
     * Returns the command to run, or null when the broadcast must be ignored: the feature is off,
     * no token is set, the token is missing or wrong, or the action is unknown.
     */
    fun parse(action: String?, token: String?, expected: String, allowed: Boolean): Command? {
        if (!allowed || token == null || expected.isBlank()) return null
        // Hash both sides first so the comparison takes the same time whatever the token's length.
        val sha = { text: String -> MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)) }
        if (!MessageDigest.isEqual(sha(token), sha(expected))) return null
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
