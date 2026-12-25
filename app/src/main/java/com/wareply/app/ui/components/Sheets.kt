// Bottom sheets that ask one question, and the shared dialog.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** Every dialog in the app: the same shape and surface, so they all look alike. */
@Composable
fun ChatDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}

/** One choice in an [OptionSheet]: a title and a short line on what it does. */
data class SheetOption<T>(val value: T, val title: String, val description: String, val icon: ImageVector)

/** A bottom sheet that asks one question and explains each answer. */
@Composable
fun <T> OptionSheet(title: String, options: List<SheetOption<T>>, selected: T?, onDismiss: () -> Unit, onSelect: (T) -> Unit) {
    ChoiceSheet(title, onDismiss) {
        Column(if (selected == null) Modifier else Modifier.selectableGroup()) {
            options.forEach { option ->
                val choose = { onSelect(option.value) }
                val action = if (selected == null) {
                    Modifier.clickable(role = Role.Button, onClick = choose)
                } else {
                    Modifier.selectable(selected = option.value == selected, role = Role.RadioButton, onClick = choose)
                }
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = UiSize.touchTarget).then(action)
                        .padding(horizontal = Space.l, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.l),
                ) {
                    Icon(option.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Text(option.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            option.description, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selected != null) RadioButton(selected = option.value == selected, onClick = null)
                }
            }
        }
    }
}

/** A bottom sheet of choices, laid out under one question. */
@Composable
internal fun ChoiceSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Space.l)) {
            Text(
                title,
                Modifier.padding(horizontal = Space.xl, vertical = Space.s).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            content()
        }
    }
}
