// Condition page: when replies are sent, by time or by what the phone is doing.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.editor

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
import com.wareply.app.ui.components.AddButton
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.ChipRow
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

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
