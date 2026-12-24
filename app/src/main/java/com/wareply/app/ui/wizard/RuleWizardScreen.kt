// The step-by-step rule setup: one question per screen, then a review that saves the rule.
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
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.draft.BottomStrip
import com.wareply.app.ui.editor.ReplyStep
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.util.UUID

/** Keeps the answers across rotation and process death. */
private val answersSaver = listSaver<WizardAnswers, Any>(
    save = {
        listOf(
            it.goal?.name.orEmpty(), it.keywords, it.reply, it.contacts.name, it.groups, it.anyTime,
            it.hours.days.sorted().joinToString(","), it.hours.start, it.hours.end,
            ArrayList(it.options.flatMap { option -> listOf(option.answer, option.reply) }),
        )
    },
    restore = {
        WizardAnswers(
            goal = WizardGoal.entries.firstOrNull { goal -> goal.name == it[0] },
            keywords = it[1] as String,
            reply = it[2] as String,
            contacts = ContactFilter.valueOf(it[3] as String),
            groups = it[4] as Boolean,
            anyTime = it[5] as Boolean,
            hours = Schedule(
                days = (it[6] as String).split(',').mapNotNull(String::toIntOrNull).toSet(),
                start = it[7] as Int,
                end = it[8] as Int,
            ),
            options = (it.getOrNull(9) as? List<*>).orEmpty().filterIsInstance<String>().chunked(2)
                .filter { pair -> pair.size == 2 }.map { (answer, reply) -> MenuOption(answer, reply) },
        )
    },
)

/** The wizard. A [startGoal] picked on the rule list skips straight to that goal's first question. */
@Composable
fun RuleWizardScreen(vm: AppViewModel, startGoal: WizardGoal?) {
    val resources = LocalResources.current
    var answers by rememberSaveable(stateSaver = answersSaver) {
        mutableStateOf(startGoal?.let { WizardAnswers().withGoal(it, resources) } ?: WizardAnswers())
    }
    var step by rememberSaveable {
        mutableStateOf(startGoal?.let { RuleWizard.next(it, WizardStep.GOAL) } ?: WizardStep.GOAL)
    }
    val id = rememberSaveable { UUID.randomUUID().toString() }
    val steps = RuleWizard.steps(answers.goal)
    val rule = answers.goal?.let { RuleWizard.build(answers, id, resources.getString(it.text().name)) }

    fun back() {
        val before = RuleWizard.previous(answers.goal, step)
        // A goal picked on Home already answered the first question, so back from the next one returns to Home, not to the goal list.
        if (before == null || (startGoal != null && before == WizardStep.GOAL)) vm.back() else step = before
    }

    fun choose(goal: WizardGoal) {
        answers = answers.withGoal(goal, resources)
        step = RuleWizard.next(goal, WizardStep.GOAL) ?: WizardStep.GOAL
    }

    // The system back gesture steps back through the questions before it leaves the wizard.
    BackHandler(enabled = step != WizardStep.GOAL, onBack = ::back)
    val last = step == WizardStep.REVIEW
    // The step's buttons sit in a bar pinned at the bottom, so Next is in the same place on every step.
    val bottomBar: (@Composable () -> Unit)? = if (step == WizardStep.GOAL) {
        null
    } else {
        {
            BottomStrip {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    val height = Modifier.weight(1f).heightIn(min = UiSize.touchTarget + Space.s)
                    // The full editor opens one unsaved rule, so a menu's choices would be lost there; menus are edited after saving.
                    if (last && rule != null && answers.goal != WizardGoal.MENU) {
                        OutlinedButton(onClick = { vm.editWizardRule(rule) }, modifier = height) {
                            Text(stringResource(R.string.wizard_edit_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(
                        onClick = {
                            if (last) {
                                rule?.let { vm.addRule(it, RuleWizard.followUps(answers, it.id) { UUID.randomUUID().toString() }) }
                            } else {
                                RuleWizard.next(answers.goal, step)?.let { step = it }
                            }
                        },
                        enabled = RuleWizard.canContinue(step, answers),
                        modifier = height,
                    ) { Text(stringResource(if (last) R.string.wizard_save else R.string.wizard_next), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
    SubPage(stringResource(R.string.wizard_title), ::back, spacing = Space.l, bottomBar = bottomBar) {
        // The first question picks the kind of rule, which decides how many steps follow, so it shows no count.
        if (step != WizardStep.GOAL) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Text(
                    stringResource(R.string.wizard_progress, steps.indexOf(step) + 1, steps.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LinearProgressIndicator(
                    progress = { (steps.indexOf(step) + 1f) / steps.size },
                    modifier = Modifier.fillMaxWidth(),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
        Text(
            stringResource(step.question()),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        when (step) {
            WizardStep.GOAL -> {
                CardSurface { StarterChoices(::choose, vm::newRule, vm::openDraft) }
            }

            WizardStep.KEYWORDS -> KeywordsStep(answers) { answers = it }

            WizardStep.REPLY -> ReplyStep(answers) { answers = it }

            WizardStep.WHO -> WhoStep(answers) { answers = it }

            WizardStep.OPTIONS -> OptionsStep(answers) { answers = it }

            WizardStep.WHEN -> WhenStep(answers) { answers = it }

            WizardStep.REVIEW -> rule?.let { ReviewStep(it, answers.options.size.takeIf { answers.goal == WizardGoal.MENU }) }
        }
    }
}

private fun WizardStep.question(): Int = when (this) {
    WizardStep.GOAL -> R.string.wizard_q_goal
    WizardStep.KEYWORDS -> R.string.wizard_q_keywords
    WizardStep.REPLY -> R.string.wizard_q_reply
    WizardStep.WHO -> R.string.wizard_q_who
    WizardStep.WHEN -> R.string.wizard_q_when
    WizardStep.OPTIONS -> R.string.wizard_q_options
    WizardStep.REVIEW -> R.string.wizard_q_review
}
