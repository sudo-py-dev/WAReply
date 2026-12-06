// What the status card on Home says. Pure logic, so the states can be tested without a device.
package com.wareply.app.ui

/** The one-line state of the app: working, or the first thing that stops it from replying. */
internal enum class HomeStatus { OK, NO_ACCESS, DISCONNECTED, OFF, NO_RULE_ON }

/**
 * Access comes first, then a listener Android never bound, then the master switch, then whether any rule is on: with every
 * rule switched off (by the user, or by an update that asked for a review) nothing can answer, so it must not say "on".
 */
internal fun homeStatus(access: Boolean, connected: Boolean, enabled: Boolean, anyRuleOn: Boolean = true): HomeStatus = when {
    !access -> HomeStatus.NO_ACCESS
    !connected -> HomeStatus.DISCONNECTED
    !enabled -> HomeStatus.OFF
    !anyRuleOn -> HomeStatus.NO_RULE_ON
    else -> HomeStatus.OK
}

/** True when at least one top-level rule is switched on. Follow-ups only answer after their parent, so they do not count. */
internal fun anyRuleOn(rules: List<com.wareply.app.rules.Rule>): Boolean = rules.any { it.enabled && !it.isFollowUp }

/** Only the access problems are errors; a switch the user turned off is a choice. */
internal val HomeStatus.isError: Boolean get() = this == HomeStatus.NO_ACCESS || this == HomeStatus.DISCONNECTED
