// Pages for a rule's optional conditions: who gets replies, when, how long to wait, and pauses.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CancelScheduleSend
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.isInputValid
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.ChatEntry
import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.PhoneState
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.Schedule
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** A condition page. Changes are saved as they are made, so the back arrow is the only way out and nothing is ever discarded. */
@Composable
fun ConditionPage(
    title: String,
    onDone: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) = SubPage(
    title, onDone, snackbar, spacing = Space.m,
) { CompositionLocalProvider(LocalTonalCards provides true) { content() } }

@Composable
fun WhoScreen(
    rule: Rule,
    problems: List<RuleProblem>,
    change: ((Rule) -> Rule) -> Unit,
    onDone: () -> Unit,
) {
    // Opening this page is the review an update asked for: the mark goes, and the rule stays off until the user turns it on.
    LaunchedEffect(rule.id) {
        if (rule.reviewWho) change { it.copy(reviewWho = false) }
    }
    ConditionPage(stringResource(R.string.who), onDone) {
        RecipientOptions(rule, problems, change)
    }
}

@Composable
internal fun RecipientOptions(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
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
            SenderChoices(rule.contacts, enabled = rule.only.isEmpty()) { filter -> change { it.copy(contacts = filter) } }
            if (rule.only.isNotEmpty()) Hint(stringResource(R.string.only_list_decides))
        }
    }
    val invalid = RuleProblem.NAME_INVALID in problems
    ChatList(stringResource(R.string.only_these), stringResource(R.string.only_these_info), rule.only, invalid) { list ->
        change { it.copy(only = list) }
    }
    // The skip list is rarely needed, so it stays behind a link until it is used or already has names.
    var showSkip by rememberSaveable { mutableStateOf(false) }
    if (showSkip || rule.ignore.isNotEmpty()) {
        ChatList(stringResource(R.string.never_these), stringResource(R.string.never_these_info), rule.ignore, invalid) { list ->
            change { it.copy(ignore = list) }
        }
    } else {
        TextButton(onClick = { showSkip = true }, Modifier.padding(horizontal = Space.s)) { Text(stringResource(R.string.add_exception)) }
    }
}

/** One list of chats on its own card: a field to type a name, a contact picker, and the names so far. */
@Composable
private fun ChatList(
    title: String,
    hint: String,
    names: List<String>,
    showInvalid: Boolean,
    onChange: (List<String>) -> Unit,
) {
    var entry by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    // Open the whole list when a bad number needs fixing, so it is never hidden behind "Show all".
    var showAll by rememberSaveable { mutableStateOf(showInvalid && names.any(::invalidListNumber)) }
    val full = names.size >= Rule.MAX_NAMES
    fun add(candidate: String?): Boolean {
        val value = candidate?.trim().orEmpty()
        val phone = RuleEngine.phoneNumber(value)
        val normalized = phone ?: value
        val known = ChatEntry.parts(normalized).map { (RuleEngine.phoneNumber(it) ?: it).lowercase() }
        val duplicate = names.any { old -> ChatEntry.parts(old).any { (RuleEngine.phoneNumber(it) ?: it).lowercase() in known } }
        error = when {
            candidate == null -> R.string.contact_unreadable
            value.startsWith('+') && phone == null -> R.string.number_invalid
            duplicate -> R.string.already_listed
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
    val pick = rememberContactPicker { add(it) }

    SectionCard(title) {
        ChatTextField(
            value = entry,
            onValueChange = {
                if (it.length <= Rule.MAX_NAME_ENTRY) {
                    entry = it
                    error = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.name_entry)) },
            enabled = !full,
            singleLine = true,
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.isNotBlank()) FieldIconButton(Icons.Filled.Add, stringResource(R.string.add_chat)) { addTyped() }
                    FieldIconButton(Icons.Outlined.Contacts, stringResource(R.string.add_from_contacts), enabled = !full) { pick() }
                }
            },
            isError = error != null,
            supportingText = (error ?: R.string.list_full.takeIf { full })?.let { message ->
                { Text(stringResource(message)) }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addTyped() }),
        )
        HintRow(hint, title, stringResource(R.string.who_lists_help))
        // A list can hold 50 chats, so: newest first, a short preview, and the field above filters as you type.
        if (names.isNotEmpty()) {
            Column {
                ChatListView.visible(names, entry, showAll).forEach { name ->
                    key(name) {
                        ChatEntryRow(name, bad = showInvalid && invalidListNumber(name)) { onChange(names - name) }
                    }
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
    // A picked contact shows its name, with the number under it; the stored entry holds both.
    val shownName = ChatEntry.name(name)
    val secondary = ChatEntry.number(name)?.takeIf { shownName != it }
    val number = shownName.trimStart().startsWith('+')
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
                val initial = ChatListView.initial(shownName)
                if (initial == null) {
                    Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(UiSize.iconS))
                } else {
                    Text(initial, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                shownName,
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = if (number) TextDirection.Ltr else TextDirection.Content),
                color = if (bad) colors.error else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            secondary?.let {
                Text(
                    it, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (bad) Text(stringResource(R.string.number_invalid), style = MaterialTheme.typography.bodySmall, color = colors.error)
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_name, shownName))
        }
    }
}

private fun invalidListNumber(name: String): Boolean =
    name.trimStart().startsWith('+') && '*' !in name && RuleEngine.phoneNumber(name) == null

/** Which time of which window the time dialog is changing. */
private data class TimeEdit(val window: Int, val start: Boolean)

@Composable
fun WhenScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    var editing by rememberSaveable(stateSaver = TimeEditSaver) { mutableStateOf<TimeEdit?>(null) }
    ConditionPage(stringResource(R.string.when_title), onDone) {
        CardSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Segmented(
                    listOf(false to stringResource(R.string.when_always), true to stringResource(R.string.when_set)),
                    rule.schedule != null,
                ) { set -> change { it.copy(schedule = if (set) it.schedule ?: Schedule() else null) } }
                val windows = RuleEngine.times(rule)
                windows.forEachIndexed { index, window ->
                    TimeWindow(
                        window,
                        removable = windows.size > 1,
                        onChange = { updated -> change { it.withWindow(index, updated) } },
                        onEdit = { start -> editing = TimeEdit(index, start) },
                        onRemove = { change { it.withoutWindow(index) } },
                    )
                }
                if (rule.schedule != null) {
                    if (windows.any { it.days.isEmpty() }) {
                        Text(stringResource(R.string.days_required), color = MaterialTheme.colorScheme.error)
                    }
                    if (windows.size < Rule.MAX_TIMES) {
                        AddButton(
                            stringResource(R.string.add_more_times),
                            { change { it.copy(moreTimes = it.moreTimes + Schedule()) } },
                            Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
                        )
                    }
                    Hint(stringResource(R.string.hours_info))
                }
                PhoneStates(rule, change)
            }
        }
        val edit = editing
        val window = edit?.let { RuleEngine.times(rule).getOrNull(it.window) }
        if (edit != null && window != null) {
            TimeDialog(if (edit.start) window.start else window.end, onDismiss = { editing = null }) { minute ->
                change { it.withWindow(edit.window, if (edit.start) window.copy(start = minute) else window.copy(end = minute)) }
                editing = null
            }
        }
    }
}

private val TimeEditSaver = Saver<TimeEdit?, List<Int>>(
    save = { edit -> edit?.let { listOf(it.window, if (it.start) 1 else 0) } ?: emptyList() },
    restore = { saved -> if (saved.size == 2) TimeEdit(saved[0], saved[1] == 1) else null },
)

private fun Rule.withWindow(index: Int, window: Schedule): Rule =
    if (index == 0) copy(schedule = window) else copy(moreTimes = moreTimes.toMutableList().apply { set(index - 1, window) })

private fun Rule.withoutWindow(index: Int): Rule = when {
    index > 0 -> copy(moreTimes = moreTimes.filterIndexed { i, _ -> i != index - 1 })
    moreTimes.isNotEmpty() -> copy(schedule = moreTimes.first(), moreTimes = moreTimes.drop(1))
    else -> this
}

/** One time window with its own time dialog, for the setup wizard. */
@Composable
internal fun ScheduleOptions(schedule: Schedule, onChange: (Schedule) -> Unit) {
    var editing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    TimeWindow(schedule, removable = false, onChange = onChange, onEdit = { start -> editing = start }, onRemove = {})
    editing?.let { start ->
        TimeDialog(if (start) schedule.start else schedule.end, onDismiss = { editing = null }) { minute ->
            onChange(if (start) schedule.copy(start = minute) else schedule.copy(end = minute))
            editing = null
        }
    }
}

/** One time window: an all-day switch, the days as round toggles, and its start and end times. */
@Composable
private fun TimeWindow(
    window: Schedule,
    removable: Boolean,
    onChange: (Schedule) -> Unit,
    onEdit: (start: Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val locale = locale()
    val colors = MaterialTheme.colorScheme
    val allDay = window.start == window.end
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CheckChoice(allDay, stringResource(R.string.all_day), Modifier.weight(1f)) {
                    onChange(if (allDay) window.copy(start = 9 * 60, end = 17 * 60) else window.copy(start = 0, end = 0))
                }
                if (removable) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.remove_times))
                    }
                }
            }
            // All seven days on one row: each circle shrinks to fit a narrow screen instead of wrapping one day onto a line of its own.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val day = minOf(UiSize.touchTarget, (maxWidth - Space.xs * (DAYS_IN_WEEK - 1)) / DAYS_IN_WEEK)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { DayToggles(window, day, onChange) }
            }
            if (!allDay) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    FilledTonalButton(onClick = { onEdit(true) }, contentPadding = UiSize.buttonPadding, modifier = Modifier.weight(1f)) {
                        Text(formatMinute(window.start, locale), style = MaterialTheme.typography.titleMedium)
                    }
                    Text("–", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(onClick = { onEdit(false) }, contentPadding = UiSize.buttonPadding, modifier = Modifier.weight(1f)) {
                        Text(formatMinute(window.end, locale), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** The days of the week as round toggles, [size] across, in the order the locale starts its week. */
@Composable
private fun DayToggles(window: Schedule, size: Dp, onChange: (Schedule) -> Unit) {
    val locale = locale()
    val colors = MaterialTheme.colorScheme
    orderedDays(locale).forEach { day ->
        val on = day.value in window.days
        Surface(
            shape = CircleShape,
            color = if (on) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (on) colors.onPrimaryContainer else colors.onSurfaceVariant,
            border = if (on) null else BorderStroke(UiSize.hairline, colors.outline),
            modifier = Modifier.size(size)
                .selectable(selected = on, role = Role.Checkbox) {
                    onChange(window.copy(days = if (on) window.days - day.value else window.days + day.value))
                }
                .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(day.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private const val DAYS_IN_WEEK = 7

@Composable
private fun PhoneStates(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    Text(stringResource(R.string.phone_title), style = MaterialTheme.typography.titleMedium)
    ChipRow(
        listOf(
            PhoneState.LOCKED to stringResource(R.string.phone_locked),
            PhoneState.CHARGING to stringResource(R.string.phone_charging),
            PhoneState.SILENT to stringResource(R.string.phone_silent),
            PhoneState.DO_NOT_DISTURB to stringResource(R.string.phone_dnd),
            PhoneState.CAR_MODE to stringResource(R.string.phone_car),
        ),
        isSelected = { it in rule.phone },
    ) { state -> change { it.copy(phone = if (state in it.phone) it.phone - state else it.phone + state) } }
    Hint(stringResource(R.string.phone_info))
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
        DelayOptions(rule, change)
    }
}

@Composable
internal fun DelayOptions(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    // Titles only the help sheet: the page title or section header above already names the card.
    val title = stringResource(R.string.delay_wait)
    SectionCard(null) {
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
        ChatRangeSlider(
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
        val presets = listOf(0 to 0, 5 to 15, 30 to 60, 60 to 180)
        ChipRow(
            presets.map { (low, high) ->
                (low to high) to if (high == 0) stringResource(R.string.off) else stringResource(R.string.seconds_range, low, high)
            },
            isSelected = { it == (rule.delayMin to rule.delayMax) },
        ) { (low, high) -> change { it.copy(delayMin = low, delayMax = high) } }
        HintRow(stringResource(R.string.delay_info), title, stringResource(R.string.delay_help))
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

/** The pause choices: fixed lengths, a time of day, once per chat, or a custom length. */
private enum class PauseChoice { OFF, HOUR, DAY, WEEK, UNTIL, ONCE, CUSTOM }

private fun pauseChoice(rule: Rule): PauseChoice = when {
    rule.once -> PauseChoice.ONCE
    rule.pauseUntil >= 0 -> PauseChoice.UNTIL
    rule.pauseMinutes <= 0 -> PauseChoice.OFF
    rule.pauseMinutes == 60 -> PauseChoice.HOUR
    rule.pauseMinutes == 24 * 60 -> PauseChoice.DAY
    rule.pauseMinutes == Rule.MAX_PAUSE -> PauseChoice.WEEK
    else -> PauseChoice.CUSTOM
}

@Composable
fun PauseScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    var custom by rememberSaveable { mutableStateOf(pauseChoice(rule) == PauseChoice.CUSTOM) }
    // Minutes unless the length is whole hours, so a 5-minute pause never shows as "1 hour".
    var inHours by rememberSaveable { mutableStateOf(rule.pauseMinutes > 0 && rule.pauseMinutes % 60 == 0) }
    var amount by rememberSaveable {
        mutableStateOf(
            when {
                rule.pauseMinutes <= 0 -> ""
                inHours -> (rule.pauseMinutes / 60).toString()
                else -> rule.pauseMinutes.toString()
            },
        )
    }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val choice = if (custom) PauseChoice.CUSTOM else pauseChoice(rule)
    val title = stringResource(R.string.pause_title)
    val locale = locale()
    ConditionPage(stringResource(R.string.pause), onDone) {
        // The page title names the card; [title] heads only the help sheet.
        SectionCard(null) {
            ChoiceChips(
                listOf(
                    PauseChoice.OFF to stringResource(R.string.off),
                    PauseChoice.HOUR to pauseSummary(60),
                    PauseChoice.DAY to pauseSummary(24 * 60),
                    PauseChoice.WEEK to pauseSummary(Rule.MAX_PAUSE),
                    PauseChoice.UNTIL to stringResource(R.string.pause_until),
                    PauseChoice.ONCE to stringResource(R.string.pause_once),
                    PauseChoice.CUSTOM to stringResource(R.string.custom),
                ),
                choice,
            ) { picked ->
                custom = picked == PauseChoice.CUSTOM
                when (picked) {
                    PauseChoice.OFF -> change { it.copy(pauseMinutes = 0, once = false, pauseUntil = -1) }

                    PauseChoice.HOUR -> change { it.copy(pauseMinutes = 60, once = false, pauseUntil = -1) }

                    PauseChoice.DAY -> change { it.copy(pauseMinutes = 24 * 60, once = false, pauseUntil = -1) }

                    PauseChoice.WEEK -> change { it.copy(pauseMinutes = Rule.MAX_PAUSE, once = false, pauseUntil = -1) }

                    PauseChoice.ONCE -> change { it.copy(pauseMinutes = 0, once = true, pauseUntil = -1) }

                    PauseChoice.UNTIL -> {
                        change { it.copy(pauseMinutes = 0, once = false, pauseUntil = it.pauseUntil.takeIf { m -> m >= 0 } ?: (9 * 60)) }
                        pickingTime = true
                    }

                    PauseChoice.CUSTOM -> change { it.copy(once = false, pauseUntil = -1) }
                }
            }
            if (choice == PauseChoice.UNTIL) {
                TextButton(onClick = { pickingTime = true }, contentPadding = UiSize.buttonPadding) {
                    Text(stringResource(R.string.pause_until_value, formatMinute(rule.pauseUntil.coerceAtLeast(0), locale)))
                }
            }
            if (choice == PauseChoice.CUSTOM) {
                Segmented(
                    listOf(false to stringResource(R.string.pause_minutes), true to stringResource(R.string.pause_hours)),
                    inHours,
                ) { hours ->
                    inHours = hours
                    val value = amount.toIntOrNull() ?: 0
                    change { it.copy(pauseMinutes = (if (hours) value * 60 else value).coerceAtMost(Rule.MAX_PAUSE)) }
                }
                ChatTextField(
                    value = amount,
                    onValueChange = { text ->
                        if (text.length > 6) return@ChatTextField
                        val digits = text.filter(Char::isDigit)
                        val max = if (inHours) Rule.MAX_PAUSE / 60 else Rule.MAX_PAUSE
                        val value = if (digits.isEmpty()) 0 else (digits.toIntOrNull() ?: max).coerceAtMost(max)
                        amount = if (digits.isEmpty()) "" else value.toString()
                        change { it.copy(pauseMinutes = if (inHours) value * 60 else value) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.pause_amount)) },
                    supportingText = { Text(stringResource(R.string.pause_max_week)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
            HintRow(stringResource(R.string.pause_info), title, stringResource(R.string.pause_help))
        }
    }
    if (pickingTime) {
        TimeDialog(rule.pauseUntil.coerceAtLeast(0), onDismiss = { pickingTime = false }) { minute ->
            change { it.copy(pauseUntil = minute, pauseMinutes = 0, once = false) }
            pickingTime = false
        }
    }
}

/** One option that can be on or off, as a plain checkbox row like the radio rows. */
@Composable
fun CheckChoice(checked: Boolean, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget).toggleable(value = checked, role = Role.Checkbox) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun Choice(
    selected: Boolean,
    label: String,
    supporting: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = if (supporting != null) Space.xs else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            supporting?.let { Hint(it) }
        }
        icon?.let { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Which private-chat senders get the reply. */
@Composable
internal fun SenderChoices(selected: ContactFilter, enabled: Boolean = true, onSelect: (ContactFilter) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        listOf(
            ContactFilter.EVERYONE to R.string.everyone,
            ContactFilter.SAVED to R.string.sender_saved,
            ContactFilter.UNKNOWN to R.string.sender_unknown,
        ).forEach { (filter, label) ->
            Choice(selected == filter, stringResource(label), enabled = enabled) { onSelect(filter) }
        }
    }
}
