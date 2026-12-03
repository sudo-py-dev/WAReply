// Pages for a rule's optional conditions: who gets replies, when, how long to wait, and pauses.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.Schedule
import com.wareply.app.ui.theme.Space
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** A condition page: a title, a Done button that returns to the rule, and scrolling cards. */
@Composable
fun ConditionPage(
    title: String,
    onDone: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(title) },
                actions = { Button(onClick = onDone, modifier = Modifier.padding(end = Space.s)) { Text(stringResource(R.string.done)) } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.l),
            ) { content() }
        }
    }
}

@Composable
fun WhoScreen(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    ConditionPage(stringResource(R.string.who), onDone) {
        SectionCard(stringResource(R.string.chats)) {
            Segmented(
                listOf(
                    ChatScope.DIRECT to stringResource(R.string.who_individuals),
                    ChatScope.GROUPS to stringResource(R.string.who_groups),
                    ChatScope.ALL to stringResource(R.string.who_both_short),
                ),
                rule.chats,
            ) { scope -> change { it.copy(chats = scope) } }
        }
        if (rule.chats != ChatScope.GROUPS) {
            SectionCard(stringResource(R.string.senders)) {
                Segmented(
                    listOf(
                        ContactFilter.EVERYONE to stringResource(R.string.everyone),
                        ContactFilter.SAVED to stringResource(R.string.saved_contacts),
                        ContactFilter.UNKNOWN to stringResource(R.string.unknown_numbers),
                    ),
                    rule.contacts,
                ) { filter -> change { it.copy(contacts = filter) } }
                Hint(stringResource(R.string.senders_info))
            }
        }
        val invalid = RuleProblem.NAME_INVALID in problems
        SectionCard(stringResource(R.string.only_these)) {
            NameList(rule.only, stringResource(R.string.only_these_info), invalid) { list -> change { it.copy(only = list) } }
        }
        SectionCard(stringResource(R.string.never_these)) {
            NameList(rule.ignore, stringResource(R.string.never_these_info), invalid) { list -> change { it.copy(ignore = list) } }
        }
    }
}

@Composable
private fun NameList(names: List<String>, hint: String, showInvalid: Boolean, onChange: (List<String>) -> Unit) {
    var entry by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    fun add() {
        val value = entry.trim()
        error = when {
            value.isEmpty() -> null
            value.startsWith('+') && RuleEngine.phoneNumber(value) == null -> R.string.number_invalid
            names.any { it.equals(value, ignoreCase = true) } -> R.string.already_listed
            names.size >= Rule.MAX_NAMES -> R.string.list_full
            else -> {
                onChange(names + (RuleEngine.phoneNumber(value) ?: value))
                entry = ""
                null
            }
        }
    }
    OutlinedTextField(
        value = entry,
        onValueChange = { if (it.length <= Rule.MAX_NAME_ENTRY) { entry = it; error = null } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.name_entry)) },
        singleLine = true,
        isError = error != null,
        supportingText = { Text(error?.let { stringResource(it) } ?: hint) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        trailingIcon = {
            IconButton(onClick = { add() }, enabled = entry.isNotBlank()) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add))
            }
        },
    )
    ContactPickerButton { picked ->
        error = when {
            picked == null -> R.string.contact_unreadable
            names.any { it.equals(picked, ignoreCase = true) } -> R.string.already_listed
            names.size >= Rule.MAX_NAMES -> R.string.list_full
            else -> {
                onChange(names + picked)
                null
            }
        }
    }
    if (names.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            names.forEach { name ->
                val bad = showInvalid && name.startsWith('+') && RuleEngine.phoneNumber(name) == null
                InputChip(
                    selected = false,
                    onClick = { onChange(names - name) },
                    label = {
                        Text(name, style = MaterialTheme.typography.labelLarge.copy(
                            textDirection = if (name.startsWith('+')) TextDirection.Ltr else TextDirection.Content))
                    },
                    trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_name, name)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = if (bad) androidx.compose.material3.InputChipDefaults.inputChipColors(
                        labelColor = MaterialTheme.colorScheme.error) else androidx.compose.material3.InputChipDefaults.inputChipColors(),
                )
            }
        }
    }
}

@Composable
fun WhenScreen(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val locale = locale()
    ConditionPage(stringResource(R.string.when_title), onDone) {
        SectionCard(stringResource(R.string.active)) {
            Segmented(
                listOf(false to stringResource(R.string.when_always), true to stringResource(R.string.when_set)),
                rule.schedule != null,
            ) { set -> change { it.copy(schedule = if (set) it.schedule ?: Schedule() else null) } }
            if (rule.schedule == null) Hint(stringResource(R.string.when_always_info))
        }
        val schedule = rule.schedule
        if (schedule != null) {
            SectionCard(stringResource(R.string.days)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    orderedDays(locale).forEach { day ->
                        val on = day.value in schedule.days
                        FilterChip(
                            selected = on,
                            onClick = {
                                change { it.copy(schedule = schedule.copy(days = if (on) schedule.days - day.value else schedule.days + day.value)) }
                            },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                if (RuleProblem.DAYS_REQUIRED in problems && schedule.days.isEmpty()) {
                    Text(stringResource(R.string.days_required), color = MaterialTheme.colorScheme.error)
                }
            }
            SectionCard(stringResource(R.string.hours)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    OutlinedButton(onClick = { editing = true }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.from_time, formatMinute(schedule.start, locale)))
                    }
                    OutlinedButton(onClick = { editing = false }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.to_time, formatMinute(schedule.end, locale)))
                    }
                }
                Hint(stringResource(R.string.hours_info))
            }
            editing?.let { start ->
                TimeDialog(if (start) schedule.start else schedule.end, onDismiss = { editing = null }) { minute ->
                    change { it.copy(schedule = if (start) schedule.copy(start = minute) else schedule.copy(end = minute)) }
                    editing = null
                }
            }
        }
    }
}

@Composable
private fun TimeDialog(minute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val picker = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(picker) },
        confirmButton = { TextButton(onClick = { onPick(picker.hour * 60 + picker.minute) }) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun DelayScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    ConditionPage(stringResource(R.string.delay), onDone) {
        SectionCard(stringResource(R.string.delay_wait)) {
            Text(delaySummary(rule), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            val slider = rememberRangeSliderState(rule.delayMin.toFloat(), rule.delayMax.toFloat(),
                trackRange = 0f..Rule.MAX_DELAY.toFloat())
            // Presets change the rule directly, so keep the slider in step with it.
            LaunchedEffect(rule.delayMin, rule.delayMax) {
                slider.startValue = rule.delayMin.toFloat()
                slider.endValue = rule.delayMax.toFloat()
            }
            RangeSlider(
                state = slider,
                onValueChange = { range ->
                    slider.startValue = range.start
                    slider.endValue = range.endInclusive
                    change { it.copy(delayMin = range.start.roundToInt(), delayMax = range.endInclusive.roundToInt()) }
                },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                listOf(0 to 0, 5 to 15, 30 to 60, 60 to 180).forEach { (low, high) ->
                    FilterChip(
                        selected = rule.delayMin == low && rule.delayMax == high,
                        onClick = { change { it.copy(delayMin = low, delayMax = high) } },
                        label = { Text(if (high == 0) stringResource(R.string.off) else stringResource(R.string.seconds_range, low, high)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Hint(stringResource(R.string.delay_info))
        }
    }
}

@Composable
fun PauseScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    val presets = listOf(0, 60, 24 * 60, 7 * 24 * 60)
    var custom by rememberSaveable { mutableStateOf(rule.pauseMinutes !in presets) }
    var hours by rememberSaveable { mutableStateOf(if (rule.pauseMinutes > 0) (rule.pauseMinutes / 60).coerceAtLeast(1).toString() else "") }
    ConditionPage(stringResource(R.string.pause), onDone) {
        SectionCard(stringResource(R.string.pause_title)) {
            Column {
                presets.forEach { minutes ->
                    Choice(selected = !custom && rule.pauseMinutes == minutes, label = pauseSummary(minutes)) {
                        custom = false
                        change { it.copy(pauseMinutes = minutes) }
                    }
                }
                Choice(selected = custom, label = stringResource(R.string.custom)) { custom = true }
            }
            if (custom) {
                OutlinedTextField(
                    value = hours,
                    onValueChange = { text ->
                        val digits = text.filter(Char::isDigit).take(3)
                        hours = digits
                        val value = digits.toIntOrNull()?.coerceIn(1, Rule.MAX_PAUSE / 60) ?: 0
                        change { it.copy(pauseMinutes = value * 60) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.pause_hours)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
            Hint(stringResource(R.string.pause_info))
        }
    }
}

@Composable
fun Choice(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
