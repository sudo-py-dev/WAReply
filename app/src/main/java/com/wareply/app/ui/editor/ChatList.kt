// A rule's list of chats: add by name, number or contact, and remove.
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
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.FieldIconButton
import com.wareply.app.ui.components.HintRow
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.rememberContactPicker
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** One list of chats on its own card: a field to type a name, a contact picker, and the names so far. */
@Composable
internal fun ChatList(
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
