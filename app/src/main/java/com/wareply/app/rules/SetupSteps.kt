// The three first-run steps shown on the home screen, and which of them are already done.
package com.wareply.app.rules

enum class SetupStep { ACCESS, RULE, TURN_ON }

object SetupSteps {
    /** The steps still to do, in order. Empty once WAReply is allowed, has a rule and is on. */
    fun pending(accessGranted: Boolean, ruleCount: Int, enabled: Boolean): List<SetupStep> = buildList {
        if (!accessGranted) add(SetupStep.ACCESS)
        if (ruleCount == 0) add(SetupStep.RULE)
        if (!enabled) add(SetupStep.TURN_ON)
    }

    fun isDone(step: SetupStep, accessGranted: Boolean, ruleCount: Int, enabled: Boolean): Boolean =
        step !in pending(accessGranted, ruleCount, enabled)
}
