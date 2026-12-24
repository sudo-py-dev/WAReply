// What the status card on Home says. Pure logic, so the states can be tested without a device.
package com.wareply.app.ui.home

/** The one-line state of the app: working, or the first thing that stops it from replying. */
internal enum class HomeStatus { OK, NO_ACCESS, CONNECTING, DISCONNECTED, OFF, NO_RULE_ON }

internal const val LISTENER_GRACE_MILLIS = 4_000L

internal fun homeStatus(
    access: Boolean,
    connected: Boolean,
    enabled: Boolean,
    anyRuleOn: Boolean = true,
    waitingForListener: Boolean = false,
): HomeStatus = when {
    !access -> HomeStatus.NO_ACCESS
    !enabled -> HomeStatus.OFF
    !anyRuleOn -> HomeStatus.NO_RULE_ON
    connected -> HomeStatus.OK
    waitingForListener -> HomeStatus.CONNECTING
    else -> HomeStatus.DISCONNECTED
}

/** True when at least one top-level rule is switched on. Follow-ups only answer after their parent, so they do not count. */
internal fun anyRuleOn(rules: List<com.wareply.app.rules.Rule>): Boolean = rules.any { it.enabled && !it.isFollowUp }

/** A missing grant or a prolonged listener disconnect needs attention. */
internal val HomeStatus.isError: Boolean get() = this == HomeStatus.NO_ACCESS || this == HomeStatus.DISCONNECTED
