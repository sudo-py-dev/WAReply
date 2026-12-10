// The step-by-step rule setup: one question per screen, then a review that saves the rule.
package com.wareply.app.ui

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

private class GoalText(val name: Int, val reply: Int, val keywords: Int?)

private fun WizardGoal.text(): GoalText = when (this) {
    WizardGoal.AWAY -> GoalText(R.string.tpl_away_name, R.string.tpl_away_reply, null)
    WizardGoal.CLOSED -> GoalText(R.string.tpl_closed_name, R.string.tpl_closed_reply, null)
    WizardGoal.WELCOME -> GoalText(R.string.tpl_welcome_name, R.string.tpl_welcome_reply, null)
    WizardGoal.QUESTION -> GoalText(R.string.tpl_question_name, R.string.tpl_question_reply, R.string.tpl_question_keywords)
    WizardGoal.MENU -> GoalText(R.string.tpl_menu_name, R.string.tpl_menu_reply, R.string.tpl_menu_keywords)
    WizardGoal.CUSTOM -> GoalText(R.string.wizard_goal_custom_name, R.string.tpl_away_reply, null)
}

/** The answers with [goal] chosen. The goal's example text fills in, unless the user already wrote their own. */
private fun WizardAnswers.withGoal(goal: WizardGoal, resources: Resources): WizardAnswers {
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

/** The kinds of rule to start from, then rows to describe one for the AI or start blank. The one list of starters, used by Home and the wizard. */
@Composable
internal fun StarterChoices(onChoose: (WizardGoal) -> Unit, onBlank: () -> Unit, onDescribe: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        GoalChoices(onChoose)
        SettingRow(Icons.Outlined.AutoAwesome, stringResource(R.string.draft_start), stringResource(R.string.draft_start_desc), onClick = onDescribe)
        SettingRow(Icons.Filled.Add, stringResource(R.string.start_blank), stringResource(R.string.start_blank_desc), onClick = onBlank)
    }
}

/** The kinds of rule to start from, one row each. */
@Composable
internal fun GoalChoices(onChoose: (WizardGoal) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
        SettingRow(
            Icons.Outlined.NotificationsOff, stringResource(R.string.tpl_away_name), stringResource(R.string.tpl_away_desc),
            onClick = { onChoose(WizardGoal.AWAY) },
        )
        SettingRow(
            Icons.Outlined.AccessTime, stringResource(R.string.tpl_closed_name), stringResource(R.string.tpl_closed_desc),
            onClick = { onChoose(WizardGoal.CLOSED) },
        )
        SettingRow(
            Icons.Outlined.ChatBubbleOutline, stringResource(R.string.tpl_welcome_name), stringResource(R.string.tpl_welcome_desc),
            onClick = { onChoose(WizardGoal.WELCOME) },
        )
        SettingRow(
            Icons.Outlined.Info, stringResource(R.string.wizard_goal_question), stringResource(R.string.wizard_goal_question_desc),
            onClick = { onChoose(WizardGoal.QUESTION) },
        )
        SettingRow(
            Icons.Outlined.FormatListNumbered, stringResource(R.string.wizard_goal_menu), stringResource(R.string.wizard_goal_menu_desc),
            onClick = { onChoose(WizardGoal.MENU) },
        )
        SettingRow(
            Icons.Outlined.Tune, stringResource(R.string.wizard_goal_custom), stringResource(R.string.wizard_goal_custom_desc),
            onClick = { onChoose(WizardGoal.CUSTOM) },
        )
    }
}

@Composable
private fun KeywordsStep(answers: WizardAnswers, onChange: (WizardAnswers) -> Unit) {
    Hint(stringResource(R.string.wizard_keywords_hint))
    ChatTextField(
        value = answers.keywords,
        onValueChange = { if (it.length <= Rule.MAX_TRIGGER) onChange(answers.copy(keywords = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.wizard_keywords_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
    )
}

@Composable
private fun ReplyStep(answers: WizardAnswers, onChange: (WizardAnswers) -> Unit) {
    Hint(stringResource(R.string.wizard_reply_hint))
    ChatTextField(
        value = answers.reply,
        onValueChange = { if (it.length <= Rule.MAX_REPLY) onChange(answers.copy(reply = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.wizard_reply_label)) },
        minLines = 3,
        maxLines = 8,
        reply = true,
    )
}

@Composable
private fun WhoStep(answers: WizardAnswers, onChange: (WizardAnswers) -> Unit) {
    // The step's question is the heading, so the card has no title repeating it.
    // The groups switch shares the card and its start edge with the choices above it.
    SectionCard(null) {
        SenderChoices(answers.contacts) { onChange(answers.copy(contacts = it)) }
        HorizontalDivider(Modifier.padding(vertical = Space.xs), color = MaterialTheme.colorScheme.outlineVariant)
        val groupsState = stringResource(if (answers.groups) R.string.wizard_groups_on else R.string.wizard_groups_off)
        Row(
            Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget)
                .toggleable(value = answers.groups, role = Role.Switch) { onChange(answers.copy(groups = it)) }
                .semantics { stateDescription = groupsState },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(stringResource(R.string.wizard_groups), style = MaterialTheme.typography.bodyLarge)
                Hint(stringResource(R.string.wizard_groups_hint))
            }
            ChatSwitch(answers.groups)
        }
    }
}

@Composable
private fun WhenStep(answers: WizardAnswers, onChange: (WizardAnswers) -> Unit) {
    if (answers.goal == WizardGoal.CUSTOM) {
        Segmented(
            listOf(true to stringResource(R.string.when_always), false to stringResource(R.string.when_set)),
            answers.anyTime,
        ) { onChange(answers.copy(anyTime = it)) }
    } else {
        Hint(stringResource(R.string.wizard_closed_hint))
    }
    if (!answers.anyTime || answers.goal == WizardGoal.CLOSED) {
        ScheduleOptions(answers.hours) { onChange(answers.copy(hours = it)) }
    }
}

/** A menu's choices: one card per option with what the person sends and the reply, plus add and remove. */
@Composable
private fun OptionsStep(answers: WizardAnswers, onChange: (WizardAnswers) -> Unit) {
    val options = answers.options
    val repeated = RuleWizard.duplicateAnswers(options)
    fun update(index: Int, option: MenuOption) = onChange(answers.copy(options = options.toMutableList().also { it[index] = option }))
    Hint(stringResource(R.string.wizard_options_hint))
    options.forEachIndexed { index, option ->
        SectionCard(null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                ChatTextField(
                    value = option.answer,
                    onValueChange = { if (it.length <= Rule.MAX_TRIGGER) update(index, option.copy(answer = it)) },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.follow_up_answer)) },
                    singleLine = true,
                    isError = index in repeated,
                    supportingText = if (index in repeated) {
                        { Text(stringResource(R.string.wizard_option_repeated)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                )
                // At least one choice stays, since a menu without choices is just a reply.
                IconButton(
                    onClick = { onChange(answers.copy(options = options.filterIndexed { i, _ -> i != index })) },
                    enabled = options.size > 1,
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.wizard_option_remove, option.answer))
                }
            }
            ChatTextField(
                value = option.reply,
                onValueChange = { if (it.length <= Rule.MAX_REPLY) update(index, option.copy(reply = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.follow_up_replies)) },
                minLines = 2,
                maxLines = 6,
            )
        }
    }
    if (options.size < RuleWizard.MAX_OPTIONS) {
        AddButton(
            stringResource(R.string.wizard_option_add),
            { onChange(answers.copy(options = options + MenuOption((options.size + 1).toString(), ""))) },
            Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ReviewStep(rule: Rule, options: Int?) {
    CardSurface {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
            // One line that says both the kind of message and what happens.
            val trigger = when (rule.kind) {
                TriggerKind.ANY -> stringResource(R.string.wizard_review_any)
                TriggerKind.FIRST_MESSAGE -> stringResource(R.string.wizard_review_first)
                TriggerKind.TEXT -> stringResource(R.string.wizard_review_text, rule.trigger)
            }
            SettingRow(Icons.Outlined.Info, trigger)
            // The reply as the person will see it: a sent chat bubble, as on the AI results page.
            SettingRow(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.wizard_review_reply))
            Box(Modifier.padding(start = Space.l, end = Space.l, bottom = Space.s)) {
                OutgoingBubble(formattedHighlighted(rule.replies.first(), ""))
            }
            options?.let {
                SettingRow(
                    Icons.Outlined.FormatListNumbered, stringResource(R.string.follow_ups),
                    pluralStringResource(R.plurals.follow_up_count, it, it),
                )
            }
            SettingRow(Icons.Outlined.Group, stringResource(R.string.who), whoSummary(rule))
            SettingRow(Icons.Outlined.AccessTime, stringResource(R.string.when_title), whenSummary(rule.schedule))
        }
    }
    Hint(stringResource(R.string.wizard_review_safe, delaySummary(rule), rulePauseSummary(rule)))
}
