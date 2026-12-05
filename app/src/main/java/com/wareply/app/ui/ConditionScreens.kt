// Pages for a rule's optional conditions: who gets replies, when, how long to wait, and pauses.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CancelScheduleSend
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.isInputValid
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.Schedule
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

/**
 * A condition page. Changes apply to the rule as they are made, so the back arrow is all it needs:
 * a separate Done button did the same thing and cost space in the bar.
 */
@Composable
fun ConditionPage(
    title: String,
    onDone: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) = SubPage(title, onDone, snackbar, spacing = Space.m) { content() }

@Composable
fun WhoScreen(
    rule: Rule,
    problems: List<RuleProblem>,
    change: ((Rule) -> Rule) -> Unit,
    onDone: () -> Unit,
    defaults: Boolean = false,
) {
    ConditionPage(stringResource(if (defaults) R.string.defaults_who else R.string.who), onDone) {
        Hint(stringResource(if (defaults) R.string.defaults_who_info else R.string.who_info))
        SectionCard(stringResource(R.string.chat_type)) {
            Segmented(
                listOf(
                    ChatScope.DIRECT to stringResource(R.string.who_individuals),
                    ChatScope.GROUPS to stringResource(R.string.who_groups),
                    ChatScope.ALL to stringResource(R.string.who_both_short),
                ),
                rule.chats,
            ) { scope -> change { it.copy(chats = scope) } }
            if (rule.chats != ChatScope.GROUPS) {
                Text(
                    stringResource(R.string.senders),
                    modifier = Modifier.padding(top = Space.xs),
                    style = MaterialTheme.typography.titleSmall,
                )
                Segmented(
                    listOf(
                        ContactFilter.EVERYONE to stringResource(R.string.everyone),
                        ContactFilter.SAVED to stringResource(R.string.saved_contacts),
                        ContactFilter.UNKNOWN to stringResource(R.string.unknown_numbers),
                    ),
                    rule.contacts,
                ) { filter -> change { it.copy(contacts = filter) } }
            }
        }
        val invalid = RuleProblem.NAME_INVALID in problems
        RowGroup(
            listOf(
                {
                    ChatList(
                        Icons.Outlined.FilterAlt, Accent.ORGANIZE, stringResource(R.string.only_these),
                        stringResource(R.string.only_these_info), R.plurals.only_count, rule.only, invalid,
                    ) { list -> change { it.copy(only = list) } }
                },
                {
                    ChatList(
                        Icons.Outlined.Block, Accent.HIGHLIGHT, stringResource(R.string.never_these),
                        stringResource(R.string.never_these_info), R.plurals.ignored_count, rule.ignore, invalid,
                    ) { list -> change { it.copy(ignore = list) } }
                },
            ),
            modifier = Modifier.animateContentSize(
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                alignment = Alignment.TopStart,
            ),
        )
    }
}

@Composable
private fun ChatList(
    icon: ImageVector,
    accent: Accent,
    title: String,
    hint: String,
    countLabel: Int,
    names: List<String>,
    showInvalid: Boolean,
    onChange: (List<String>) -> Unit,
) {
    var entry by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val hasInvalid = showInvalid && names.any(::invalidListNumber)
    var expanded by rememberSaveable { mutableStateOf(hasInvalid) }
    // Open the whole list when a bad number needs fixing, so it is never hidden behind "Show all".
    var showAll by rememberSaveable { mutableStateOf(hasInvalid) }
    val expandState = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = UiSize.listRowMinHeight)
            .clickable(role = Role.Button, onClick = { expanded = !expanded })
            .semantics { stateDescription = expandState }
            .padding(horizontal = Space.l, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccentIcon(icon, accent)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (names.isNotEmpty()) {
                Hint(pluralStringResource(countLabel, names.size, names.size))
            }
        }
        DisclosureIcon(expanded)
    }
    if (!expanded) return

    val full = names.size >= Rule.MAX_NAMES
    fun add(candidate: String?): Boolean {
        val value = candidate?.trim().orEmpty()
        val phone = RuleEngine.phoneNumber(value)
        val normalized = phone ?: value
        error = when {
            candidate == null -> R.string.contact_unreadable
            value.startsWith('+') && phone == null -> R.string.number_invalid
            names.any { (RuleEngine.phoneNumber(it) ?: it).equals(normalized, ignoreCase = true) } -> R.string.already_listed
            full -> R.string.list_full
            else -> null
        }
        if (error != null || normalized.isEmpty()) return false
        onChange(names + normalized)
        return true
    }
    fun addTyped() {
        if (add(entry)) entry = ""
    }

    Column(
        Modifier.fillMaxWidth().padding(start = Space.l, end = Space.l, bottom = Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Hint(hint)
        OutlinedTextField(
            value = entry,
            onValueChange = {
                if (it.length <= Rule.MAX_NAME_ENTRY) {
                    entry = it
                    error = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.name_entry)) },
            enabled = !full,
            singleLine = true,
            trailingIcon = { ContactPickerIconButton(enabled = !full) { add(it) } },
            isError = error != null,
            supportingText = (error ?: R.string.list_full.takeIf { full })?.let { message ->
                { Text(stringResource(message)) }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addTyped() }),
        )
        AddButton(
            stringResource(R.string.add_chat), ::addTyped, Modifier.fillMaxWidth(),
            enabled = entry.isNotBlank() && !full,
        )
        // A list can hold 50 chats, so: newest first, a short preview, and the field above filters as you type.
        Column {
            ChatListView.visible(names, entry, showAll).forEach { name ->
                key(name) {
                    ChatEntryRow(name, bad = showInvalid && invalidListNumber(name)) { onChange(names - name) }
                }
            }
        }
        if (ChatListView.canExpand(names, entry)) {
            TextButton(onClick = { showAll = !showAll }) {
                Text(
                    if (showAll) {
                        stringResource(R.string.show_fewer_names)
                    } else {
                        stringResource(R.string.show_all_names, names.size)
                    },
                )
            }
        }
    }
}

/** One listed chat: an avatar, the name or number, and a separate remove button so a stray tap removes nothing. */
@Composable
private fun ChatEntryRow(name: String, bad: Boolean, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val number = name.trimStart().startsWith('+')
    Row(
        Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Surface(
            shape = CircleShape,
            color = if (bad) colors.errorContainer else colors.secondaryContainer,
            contentColor = if (bad) colors.onErrorContainer else colors.onSecondaryContainer,
            modifier = Modifier.size(UiSize.avatar),
        ) {
            Box(contentAlignment = Alignment.Center) {
                val initial = ChatListView.initial(name)
                if (initial == null) {
                    Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(UiSize.iconS))
                } else {
                    Text(initial, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = if (number) TextDirection.Ltr else TextDirection.Content),
                color = if (bad) colors.error else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (bad) Text(stringResource(R.string.number_invalid), style = MaterialTheme.typography.bodySmall, color = colors.error)
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_name, name))
        }
    }
}

private fun invalidListNumber(name: String): Boolean =
    name.trimStart().startsWith('+') && '*' !in name && RuleEngine.phoneNumber(name) == null

@Composable
fun WhenScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val locale = locale()
    ConditionPage(stringResource(R.string.when_title), onDone) {
        SectionCard(stringResource(R.string.active)) {
            Segmented(
                listOf(false to stringResource(R.string.when_always), true to stringResource(R.string.when_set)),
                rule.schedule != null,
            ) { set -> change { it.copy(schedule = if (set) it.schedule ?: Schedule() else null) } }
        }
        val schedule = rule.schedule
        if (schedule != null) {
            SectionCard(stringResource(R.string.days)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    orderedDays(locale).forEach { day ->
                        val on = day.value in schedule.days
                        FilterChip(
                            selected = on,
                            onClick = {
                                change {
                                    it.copy(
                                        schedule = schedule.copy(
                                            days = if (on) {
                                                schedule.days - day.value
                                            } else {
                                                schedule.days +
                                                    day.value
                                            },
                                        ),
                                    )
                                }
                            },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                            modifier = Modifier.heightIn(min = UiSize.touchTarget).semantics {
                                contentDescription = day.getDisplayName(TextStyle.FULL, locale)
                            },
                        )
                    }
                }
                if (schedule.days.isEmpty()) {
                    Text(stringResource(R.string.days_required), color = MaterialTheme.colorScheme.error)
                }
            }
            SectionCard(stringResource(R.string.hours)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = UiSize.buttonPadding,
                        onClick = { editing = true },
                    ) {
                        Text(stringResource(R.string.from_time, formatMinute(schedule.start, locale)), textAlign = TextAlign.Center)
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = UiSize.buttonPadding,
                        onClick = { editing = false },
                    ) {
                        Text(stringResource(R.string.to_time, formatMinute(schedule.end, locale)), textAlign = TextAlign.Center)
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
    var useClock by rememberSaveable { mutableStateOf(true) }
    val mode = if (useClock) TimePickerDisplayMode.Picker else TimePickerDisplayMode.Input
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { TimePickerDialogDefaults.Title(displayMode = mode) },
        modeToggleButton = { TimePickerDialogDefaults.DisplayModeToggle({ useClock = !useClock }, mode) },
        confirmButton = {
            TextButton(onClick = { onPick(picker.hour * 60 + picker.minute) }, enabled = picker.isInputValid) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        if (useClock) TimePicker(picker) else TimeInput(picker)
    }
}

@Composable
fun DelayScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    ConditionPage(stringResource(R.string.delay), onDone) {
        SectionCard(stringResource(R.string.delay_wait)) {
            Text(delaySummary(rule), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            val slider = rememberRangeSliderState(
                rule.delayMin.toFloat(), rule.delayMax.toFloat(),
                trackRange = 0f..Rule.MAX_DELAY.toFloat(),
            )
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Hint(pluralStringResource(R.plurals.seconds, 0, 0))
                Hint(pluralStringResource(R.plurals.seconds, Rule.MAX_DELAY, Rule.MAX_DELAY))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                listOf(0 to 0, 5 to 15, 30 to 60, 60 to 180).forEach { (low, high) ->
                    FilterChip(
                        selected = rule.delayMin == low && rule.delayMax == high,
                        onClick = { change { it.copy(delayMin = low, delayMax = high) } },
                        label = {
                            Text(
                                if (high ==
                                    0
                                ) {
                                    stringResource(R.string.off)
                                } else {
                                    stringResource(R.string.seconds_range, low, high)
                                },
                            )
                        },
                        modifier = Modifier.heightIn(min = UiSize.touchTarget),
                    )
                }
            }
            Hint(stringResource(R.string.delay_info))
        }
        SectionCard(stringResource(R.string.cancel_pending_section)) {
            SwitchRow(
                Icons.Outlined.CancelScheduleSend,
                stringResource(R.string.cancel_pending_title),
                stringResource(R.string.cancel_pending_info),
                rule.cancelPending,
            ) { on -> change { it.copy(cancelPending = on) } }
        }
    }
}

@Composable
fun PauseScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    val minutesPerHour = 60
    val maxHours = Rule.MAX_PAUSE / minutesPerHour
    val presets = listOf(0, minutesPerHour, 24 * minutesPerHour, Rule.MAX_PAUSE)
    var custom by rememberSaveable { mutableStateOf(!rule.once && rule.pauseMinutes !in presets) }
    var hours by rememberSaveable {
        mutableStateOf(if (rule.pauseMinutes > 0) (rule.pauseMinutes / minutesPerHour).coerceAtLeast(1).toString() else "")
    }
    ConditionPage(stringResource(R.string.pause), onDone) {
        SectionCard(stringResource(R.string.pause_title)) {
            Column(Modifier.selectableGroup()) {
                presets.forEach { minutes ->
                    Choice(selected = !custom && !rule.once && rule.pauseMinutes == minutes, label = pauseSummary(minutes)) {
                        custom = false
                        change { it.copy(pauseMinutes = minutes, once = false) }
                    }
                }
                Choice(selected = rule.once, label = stringResource(R.string.pause_once)) {
                    custom = false
                    change { it.copy(pauseMinutes = 0, once = true) }
                }
                Choice(selected = custom, label = stringResource(R.string.custom)) {
                    custom = true
                    change { it.copy(once = false) }
                }
            }
            if (custom) {
                OutlinedTextField(
                    value = hours,
                    onValueChange = { text ->
                        if (text.length > maxHours.toString().length + 1) return@OutlinedTextField
                        val digits = text.filter(Char::isDigit)
                        val value = if (digits.isEmpty()) 0 else (digits.toIntOrNull() ?: maxHours).coerceAtMost(maxHours)
                        hours = if (digits.isEmpty()) "" else value.toString()
                        change { it.copy(pauseMinutes = value * minutesPerHour) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.pause_hours)) },
                    supportingText = { Text(stringResource(R.string.pause_max_hours, maxHours)) },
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
        Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
