// Turns what the phone reports into a short list of things to fix. Pure logic, no Android APIs.
package com.wareply.app.check

import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.Outcome

/** A reason replies may not be sent, most serious first. */
enum class Finding {
    ACCESS_OFF,
    WHATSAPP_MISSING,
    LISTENER_DISCONNECTED,
    AUTOMATION_OFF,
    NO_ACTIVE_RULES,
    NO_REPLY_BUTTON,
    BATTERY_RESTRICTED,
    REPLY_ALERTS_BLOCKED,

    /** A recent reply came from an older sheet version because the sheet could not be read. */
    SHEET_STALE,
}

data class PhoneFacts(
    val access: Boolean,
    val listenerConnected: Boolean,
    val automationOn: Boolean,
    val activeRules: Int,
    val unrestrictedBattery: Boolean,
    val whatsappInstalled: Boolean,
    /** Recent log, newest first. */
    val recent: List<LogEntry> = emptyList(),
    val replyAlertsBlocked: Boolean = false,
)

object Checkup {
    /** How many of the latest log entries the reply-button check looks at. */
    const val RECENT = 5

    /** The problems found, most serious first. Empty means nothing looks wrong. */
    fun diagnose(facts: PhoneFacts): List<Finding> = buildList {
        if (!facts.access) add(Finding.ACCESS_OFF)
        if (!facts.whatsappInstalled) add(Finding.WHATSAPP_MISSING)
        // Without access the listener cannot connect, so that would only repeat the first finding.
        if (facts.access && !facts.listenerConnected) add(Finding.LISTENER_DISCONNECTED)
        if (!facts.automationOn) add(Finding.AUTOMATION_OFF)
        if (facts.activeRules == 0) add(Finding.NO_ACTIVE_RULES)
        if (noReplyButton(facts.recent)) add(Finding.NO_REPLY_BUTTON)
        if (!facts.unrestrictedBattery) add(Finding.BATTERY_RESTRICTED)
        if (facts.replyAlertsBlocked) add(Finding.REPLY_ALERTS_BLOCKED)
        if (sheetStale(facts.recent)) add(Finding.SHEET_STALE)
    }

    /** True when a recent reply came from an older sheet version because the sheet could not be read. */
    fun sheetStale(recent: List<LogEntry>): Boolean = recent.take(RECENT).any { it.stale }

    /**
     * True when a recent message came without a usable Reply button and no reply has worked since.
     * [recent] is newest first.
     */
    fun noReplyButton(recent: List<LogEntry>): Boolean {
        val latest = recent.take(RECENT)
        val lastButtonProblem = latest.indexOfFirst { it.outcome == Outcome.NO_REPLY_BUTTON }
        if (lastButtonProblem < 0) return false
        val lastReply = latest.indexOfFirst { it.outcome == Outcome.REPLIED }
        return lastReply < 0 || lastButtonProblem < lastReply
    }
}
