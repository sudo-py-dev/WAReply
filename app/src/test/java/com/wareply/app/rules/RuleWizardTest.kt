// The wizard asks only what a goal needs and builds a rule the engine and the store accept.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleWizardTest {
    private val menu = listOf(MenuOption("1", "Our prices are on the website"), MenuOption("2", "We open at 9"))

    private fun ready(goal: WizardGoal) = WizardAnswers(goal = goal, keywords = "price, hours", reply = "Hello!", options = menu)

    @Test fun aMenuAsksForItsWordsMenuTextAndOptions() {
        assertEquals(
            listOf(WizardStep.GOAL, WizardStep.KEYWORDS, WizardStep.REPLY, WizardStep.OPTIONS, WizardStep.WHO, WizardStep.REVIEW),
            RuleWizard.steps(WizardGoal.MENU),
        )
    }

    @Test fun menuOptionsNeedAnAnswerAndReplyEachAndNoRepeats() {
        val answers = ready(WizardGoal.MENU)
        assertTrue(RuleWizard.canContinue(WizardStep.OPTIONS, answers))
        assertFalse(RuleWizard.canContinue(WizardStep.OPTIONS, answers.copy(options = emptyList())))
        assertFalse(RuleWizard.canContinue(WizardStep.OPTIONS, answers.copy(options = menu + MenuOption(" ", "x"))))
        assertFalse(RuleWizard.canContinue(WizardStep.OPTIONS, answers.copy(options = menu + MenuOption("3", " "))))
        // "1" and " 1 " would answer the same message, so only the first would ever reply.
        val repeated = menu + MenuOption(" 1 ", "again")
        assertEquals(setOf(2), RuleWizard.duplicateAnswers(repeated))
        assertFalse(RuleWizard.canContinue(WizardStep.OPTIONS, answers.copy(options = repeated)))
        val tooMany = (1..RuleWizard.MAX_OPTIONS + 1).map { MenuOption("$it", "r") }
        assertFalse(RuleWizard.canContinue(WizardStep.OPTIONS, answers.copy(options = tooMany)))
    }

    @Test fun aMenuBuildsAKeywordRuleAndOneExactFollowUpPerOption() {
        val answers = ready(WizardGoal.MENU)
        val parent = RuleWizard.build(answers, "menu", "Menu")!!
        assertEquals(TriggerKind.TEXT, parent.kind)
        assertEquals(MatchType.CONTAINS, parent.matchType)
        var next = 0
        val children = RuleWizard.followUps(answers, parent.id) { "c${next++}" }
        assertEquals(listOf("c0", "c1"), children.map { it.id })
        assertTrue(children.all { it.parentId == "menu" && it.matchType == MatchType.EXACT })
        assertEquals(listOf("1", "2"), children.map { it.trigger })
        assertEquals(listOf("Our prices are on the website"), children[0].replies)
        children.forEach { assertTrue(RuleEngine.problems(it).isEmpty()) }
    }

    @Test fun otherGoalsMakeNoFollowUps() {
        assertTrue(RuleWizard.followUps(ready(WizardGoal.QUESTION), "q") { "x" }.isEmpty())
    }

    @Test fun withoutAGoalOnlyTheFirstStepIsKnown() {
        assertEquals(listOf(WizardStep.GOAL), RuleWizard.steps(null))
        assertNull(RuleWizard.previous(null, WizardStep.GOAL))
        assertNull(RuleWizard.next(null, WizardStep.GOAL))
    }

    // A goal picked on the empty rule list opens the wizard past the goal question; back still reaches it.
    @Test fun aGoalPickedBeforeOpeningStartsAtItsFirstQuestionAndBackReturnsToTheGoals() {
        WizardGoal.entries.forEach { goal ->
            val first = RuleWizard.next(goal, WizardStep.GOAL)
            assertNotNull(first)
            assertTrue(first != WizardStep.GOAL && first != WizardStep.REVIEW)
            assertEquals(WizardStep.GOAL, RuleWizard.previous(goal, first!!))
        }
    }

    @Test fun eachGoalAsksOnlyWhatItNeeds() {
        assertEquals(
            listOf(WizardStep.GOAL, WizardStep.REPLY, WizardStep.WHO, WizardStep.REVIEW),
            RuleWizard.steps(WizardGoal.AWAY),
        )
        assertEquals(RuleWizard.steps(WizardGoal.AWAY), RuleWizard.steps(WizardGoal.WELCOME))
        assertEquals(
            listOf(WizardStep.GOAL, WizardStep.KEYWORDS, WizardStep.REPLY, WizardStep.WHO, WizardStep.REVIEW),
            RuleWizard.steps(WizardGoal.QUESTION),
        )
        assertEquals(
            listOf(WizardStep.GOAL, WizardStep.REPLY, WizardStep.WHO, WizardStep.WHEN, WizardStep.REVIEW),
            RuleWizard.steps(WizardGoal.CLOSED),
        )
        assertEquals(RuleWizard.steps(WizardGoal.CLOSED), RuleWizard.steps(WizardGoal.CUSTOM))
    }

    @Test fun nextAndPreviousWalkTheSameList() {
        WizardGoal.entries.forEach { goal ->
            val steps = RuleWizard.steps(goal)
            steps.zipWithNext().forEach { (a, b) ->
                assertEquals(b, RuleWizard.next(goal, a))
                assertEquals(a, RuleWizard.previous(goal, b))
            }
            assertNull(RuleWizard.next(goal, steps.last()))
            assertNull(RuleWizard.previous(goal, steps.first()))
        }
    }

    @Test fun aStepContinuesOnlyWithAValidAnswer() {
        assertFalse(RuleWizard.canContinue(WizardStep.GOAL, WizardAnswers()))
        assertTrue(RuleWizard.canContinue(WizardStep.GOAL, ready(WizardGoal.AWAY)))
        assertFalse(RuleWizard.canContinue(WizardStep.REPLY, WizardAnswers(reply = "   ")))
        assertFalse(RuleWizard.canContinue(WizardStep.REPLY, WizardAnswers(reply = "a".repeat(Rule.MAX_REPLY + 1))))
        assertTrue(RuleWizard.canContinue(WizardStep.REPLY, WizardAnswers(reply = "a".repeat(Rule.MAX_REPLY))))
        assertFalse(RuleWizard.canContinue(WizardStep.KEYWORDS, WizardAnswers(keywords = " , ,\n")))
        assertFalse(RuleWizard.canContinue(WizardStep.KEYWORDS, WizardAnswers(keywords = "a".repeat(Rule.MAX_TRIGGER + 1))))
        assertTrue(RuleWizard.canContinue(WizardStep.KEYWORDS, WizardAnswers(keywords = "price")))
        assertTrue(RuleWizard.canContinue(WizardStep.WHO, WizardAnswers()))
    }

    @Test fun closedAndSetHoursNeedAtLeastOneDay() {
        val none = Schedule(days = emptySet())
        assertFalse(RuleWizard.canContinue(WizardStep.WHEN, ready(WizardGoal.CLOSED).copy(hours = none)))
        assertFalse(RuleWizard.canContinue(WizardStep.WHEN, ready(WizardGoal.CUSTOM).copy(anyTime = false, hours = none)))
        assertTrue(RuleWizard.canContinue(WizardStep.WHEN, ready(WizardGoal.CUSTOM).copy(anyTime = true, hours = none)))
    }

    @Test fun reviewIsReachedOnlyWhenEveryEarlierStepIsComplete() {
        assertTrue(RuleWizard.canContinue(WizardStep.REVIEW, ready(WizardGoal.QUESTION)))
        assertFalse(RuleWizard.canContinue(WizardStep.REVIEW, ready(WizardGoal.QUESTION).copy(keywords = "")))
        assertFalse(RuleWizard.canContinue(WizardStep.REVIEW, ready(WizardGoal.AWAY).copy(reply = "")))
        assertFalse(RuleWizard.canContinue(WizardStep.REVIEW, WizardAnswers()))
    }

    @Test fun nothingIsBuiltFromIncompleteAnswers() {
        assertNull(RuleWizard.build(WizardAnswers(), "id", "Name"))
        assertNull(RuleWizard.build(ready(WizardGoal.QUESTION).copy(keywords = ""), "id", "Name"))
        assertNull(RuleWizard.build(ready(WizardGoal.AWAY).copy(reply = " "), "id", "Name"))
    }

    @Test fun everyGoalBuildsARuleTheStoreAcceptsUnchanged() {
        WizardGoal.entries.forEach { goal ->
            val rule = RuleWizard.build(ready(goal), "id-$goal", "Name")
            assertNotNull(goal.name, rule)
            assertEquals(goal.name, rule, RuleStore.sanitize(rule!!))
            assertEquals(goal.name, listOf(rule), RuleStore.decode(RuleStore.encode(listOf(rule))))
            assertTrue(goal.name, RuleEngine.problems(rule).isEmpty())
        }
    }

    @Test fun goalsKeepTheTemplateBehavior() {
        assertEquals(TriggerKind.ANY, RuleWizard.build(ready(WizardGoal.AWAY), "a", "n")!!.kind)
        assertEquals(60, RuleWizard.build(ready(WizardGoal.AWAY), "a", "n")!!.pauseMinutes)
        val welcome = RuleWizard.build(ready(WizardGoal.WELCOME), "a", "n")!!
        assertEquals(TriggerKind.FIRST_MESSAGE, welcome.kind)
        assertTrue(welcome.once)
        val question = RuleWizard.build(ready(WizardGoal.QUESTION).copy(keywords = " price ,, hours \n"), "a", "n")!!
        assertEquals(TriggerKind.TEXT, question.kind)
        assertEquals("price, hours", question.trigger)
        assertEquals(CLOSED_HOURS, RuleWizard.build(ready(WizardGoal.CLOSED), "a", "n")!!.schedule)
    }

    @Test fun customHoursAreUsedOnlyWhenNotAnyTime() {
        val hours = Schedule(days = setOf(1, 2, 3), start = 8 * 60, end = 12 * 60)
        assertNull(RuleWizard.build(ready(WizardGoal.CUSTOM).copy(anyTime = true, hours = hours), "a", "n")!!.schedule)
        assertEquals(hours, RuleWizard.build(ready(WizardGoal.CUSTOM).copy(anyTime = false, hours = hours), "a", "n")!!.schedule)
        assertEquals(hours, RuleWizard.build(ready(WizardGoal.CLOSED).copy(hours = hours), "a", "n")!!.schedule)
        assertNull(RuleWizard.build(ready(WizardGoal.AWAY).copy(hours = hours), "a", "n")!!.schedule)
    }

    @Test fun whoAndGroupsDefaultToTheSafeChoice() {
        val rule = RuleWizard.build(ready(WizardGoal.AWAY), "a", "n")!!
        assertEquals(ChatScope.DIRECT, rule.chats)
        assertEquals(ContactFilter.EVERYONE, rule.contacts)
        val saved = RuleWizard.build(ready(WizardGoal.AWAY).copy(contacts = ContactFilter.SAVED, groups = true), "a", "n")!!
        assertEquals(ChatScope.ALL, saved.chats)
        assertEquals(ContactFilter.SAVED, saved.contacts)
    }
}
