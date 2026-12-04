// Shared one-phrase-at-a-time controls for text rules and reply exclusions.
package com.wareply.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.R
import com.wareply.app.ui.theme.Space

@Composable
internal fun PhraseList(
    entries: List<String>,
    @StringRes emptyLabel: Int,
    canAdd: Boolean,
    onAdd: () -> Unit,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    CardSurface(Modifier.fillMaxWidth()) {
        Column {
            entries.forEachIndexed { index, phrase ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Space.l))
                ListItem(
                    modifier = Modifier.clickable(onClickLabel = stringResource(R.string.phrase_edit)) { onEdit(index) },
                    trailingContent = {
                        IconButton(onClick = { onRemove(index) }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_name, phrase))
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        Text(
                            phrase,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                        )
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (entries.isNotEmpty()) HorizontalDivider(Modifier.padding(horizontal = Space.l))
            Column(
                Modifier.fillMaxWidth().padding(Space.l),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (entries.isEmpty()) Hint(stringResource(emptyLabel))
                AddButton(stringResource(R.string.phrase_add), onAdd, Modifier.fillMaxWidth(), enabled = canAdd)
            }
        }
    }
}

@Composable
internal fun PhraseDialog(
    original: String,
    maxLength: Int,
    onDismiss: () -> Unit,
    errorFor: (String) -> Int?,
    onSave: (String) -> Unit,
) {
    var draft by rememberSaveable(original) { mutableStateOf(original) }
    val phrase = draft.trim()
    val error = if (phrase.isNotEmpty()) errorFor(phrase) else null
    val valid = phrase.isNotEmpty() && error == null
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (original.isEmpty()) R.string.phrase_add else R.string.phrase_edit)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.replace('\n', ' ').replace('\r', ' ').take(maxLength) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.phrase_label)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                isError = error != null,
                supportingText = error?.let { message -> { Text(stringResource(message)) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onSave(phrase) }),
            )
            LaunchedEffect(focus) { focus.requestFocus() }
        },
        confirmButton = {
            TextButton(onClick = { onSave(phrase) }, enabled = valid) {
                Text(stringResource(if (original.isEmpty()) R.string.add else R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
