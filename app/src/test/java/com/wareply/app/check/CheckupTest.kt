// Exercises the "Doesn't work?" findings, without Android.
package com.wareply.app.check

import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckupTest {
    private val good = PhoneFacts(
        access = true,
        listenerConnected = true,
        automationOn = true,
        activeRules = 2,
        unrestrictedBattery = true,
        whatsappInstalled = true,
    )

    private fun entry(at: Long, outcome: Outcome) = LogEntry(at = at, chat = "Dana", outcome = outcome)

    @Test fun aHealthyPhoneHasNoFindings() {
        assertEquals(emptyList<Finding>(), Checkup.diagnose(good))
    }

    @Test fun eachProblemIsReported() {
        assertEquals(listOf(Finding.WHATSAPP_MISSING), Checkup.diagnose(good.copy(whatsappInstalled = false)))
        assertEquals(listOf(Finding.LISTENER_DISCONNECTED), Checkup.diagnose(good.copy(listenerConnected = false)))
        assertEquals(listOf(Finding.AUTOMATION_OFF), Checkup.diagnose(good.copy(automationOn = false)))
        assertEquals(listOf(Finding.NO_ACTIVE_RULES), Checkup.diagnose(good.copy(activeRules = 0)))
        assertEquals(listOf(Finding.BATTERY_RESTRICTED), Checkup.diagnose(good.copy(unrestrictedBattery = false)))
    }

    @Test fun withoutAccessOnlyTheAccessProblemIsShownForTheListener() {
        val findings = Checkup.diagnose(good.copy(access = false, listenerConnected = false))
        assertEquals(listOf(Finding.ACCESS_OFF), findings)
    }

    @Test fun aStaleSheetIsReported() {
        val stale = entry(1, Outcome.REPLIED).copy(stale = true)
        assertEquals(listOf(Finding.SHEET_STALE), Checkup.diagnose(good.copy(recent = listOf(stale))))
        assertEquals(emptyList<Finding>(), Checkup.diagnose(good.copy(recent = listOf(entry(1, Outcome.REPLIED)))))
    }

    @Test fun blockedAlertsAreSeparateFromListenerAccess() {
        assertEquals(listOf(Finding.REPLY_ALERTS_BLOCKED), Checkup.diagnose(good.copy(replyAlertsBlocked = true)))
        assertEquals(
            listOf(Finding.ACCESS_OFF, Finding.REPLY_ALERTS_BLOCKED),
            Checkup.diagnose(good.copy(access = false, listenerConnected = true, replyAlertsBlocked = true)),
        )
    }

    @Test fun findingsAreOrderedMostSeriousFirst() {
        val findings = Checkup.diagnose(
            PhoneFacts(
                access = false, listenerConnected = false, automationOn = false, activeRules = 0,
                unrestrictedBattery = false, whatsappInstalled = false,
                recent = listOf(entry(1, Outcome.NO_REPLY_BUTTON)),
            ),
        )
        assertEquals(
            listOf(
                Finding.ACCESS_OFF, Finding.WHATSAPP_MISSING, Finding.AUTOMATION_OFF,
                Finding.NO_ACTIVE_RULES, Finding.NO_REPLY_BUTTON, Finding.BATTERY_RESTRICTED,
            ),
            findings,
        )
    }

    @Test fun missingReplyButtonNeedsARecentUnansweredProblem() {
        assertFalse(Checkup.noReplyButton(emptyList()))
        assertFalse(Checkup.noReplyButton(listOf(entry(2, Outcome.NO_RULE), entry(1, Outcome.COOLDOWN))))
        assertTrue(Checkup.noReplyButton(listOf(entry(2, Outcome.NO_REPLY_BUTTON))))
        // Newest first: a reply after the problem means it was fixed.
        assertFalse(Checkup.noReplyButton(listOf(entry(3, Outcome.REPLIED), entry(2, Outcome.NO_REPLY_BUTTON))))
        // A problem after the last reply still counts.
        assertTrue(Checkup.noReplyButton(listOf(entry(3, Outcome.NO_REPLY_BUTTON), entry(2, Outcome.REPLIED))))
    }

    @Test fun onlyTheLatestEntriesAreChecked() {
        val old = entry(1, Outcome.NO_REPLY_BUTTON)
        val newer = (2..Checkup.RECENT + 1).map { entry(it.toLong(), Outcome.NO_RULE) }.reversed()
        assertFalse(Checkup.noReplyButton(newer + old))
    }
}
