// The ready-made texts for each goal of the step-by-step rule setup.
package com.wareply.app.ui.wizard

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.CLOSED_HOURS
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.MenuOption
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleWizard
import com.wareply.app.rules.Schedule
import com.wareply.app.rules.TriggerKind
import com.wareply.app.rules.WizardAnswers
import com.wareply.app.rules.WizardGoal
import com.wareply.app.rules.WizardStep
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.util.UUID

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
