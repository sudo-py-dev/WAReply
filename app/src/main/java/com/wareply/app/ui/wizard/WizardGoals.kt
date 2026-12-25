// The ready-made texts for each goal of the step-by-step rule setup.
package com.wareply.app.ui.wizard

import android.content.res.Resources
import com.wareply.app.R
import com.wareply.app.rules.CLOSED_HOURS
import com.wareply.app.rules.MenuOption
import com.wareply.app.rules.WizardAnswers
import com.wareply.app.rules.WizardGoal

internal class GoalText(val name: Int, val reply: Int, val keywords: Int?)

internal fun WizardGoal.text(): GoalText = when (this) {
    WizardGoal.AWAY -> GoalText(R.string.tpl_away_name, R.string.tpl_away_reply, null)
    WizardGoal.CLOSED -> GoalText(R.string.tpl_closed_name, R.string.tpl_closed_reply, null)
    WizardGoal.WELCOME -> GoalText(R.string.tpl_welcome_name, R.string.tpl_welcome_reply, null)
    WizardGoal.QUESTION -> GoalText(R.string.tpl_question_name, R.string.tpl_question_reply, R.string.tpl_question_keywords)
    WizardGoal.MENU -> GoalText(R.string.tpl_menu_name, R.string.tpl_menu_reply, R.string.tpl_menu_keywords)
    WizardGoal.CUSTOM -> GoalText(R.string.wizard_goal_custom_name, R.string.tpl_away_reply, null)
}

/** The answers with [goal] chosen. The goal's example text fills in, unless the user already wrote their own. */
internal fun WizardAnswers.withGoal(goal: WizardGoal, resources: Resources): WizardAnswers {
    val text = goal.text()
    val previous = this.goal?.text()
    val ownReply = reply.isNotBlank() && reply != previous?.let { resources.getString(it.reply) }
    return copy(
        goal = goal,
        reply = if (ownReply) reply else resources.getString(text.reply),
        keywords = keywords.ifBlank { text.keywords?.let(resources::getString).orEmpty() },
        anyTime = true,
        hours = CLOSED_HOURS,
        // A menu starts with example choices that match its example text, so the user edits instead of starting blank.
        options = if (goal == WizardGoal.MENU && options.isEmpty()) exampleOptions(resources) else options,
    )
}

private fun exampleOptions(resources: Resources): List<MenuOption> = listOf(
    MenuOption("1", resources.getString(R.string.tpl_menu_option_1)),
    MenuOption("2", resources.getString(R.string.tpl_menu_option_2)),
    MenuOption("3", resources.getString(R.string.tpl_menu_option_3)),
)
