// Fields that pick the AI provider and the model.
package com.wareply.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.InfoButton
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiModels
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.AiProvider
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProviderPicker(provider: AiProvider, onSelect: (AiProvider) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val customLabel = stringResource(R.string.ai_custom)
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        ChatTextField(
            value = provider.title.ifEmpty { customLabel },
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.ai_provider)) },
            leadingIcon = {
                Icon(if (provider == AiProvider.CUSTOM) Icons.Outlined.Build else Icons.Outlined.Hub, contentDescription = null)
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AiProvider.choices.forEach { choice ->
                val chosen = choice == provider
                DropdownMenuItem(
                    text = { Text(choice.title.ifEmpty { customLabel }) },
                    onClick = {
                        expanded = false
                        if (!chosen) onSelect(choice)
                    },
                    modifier = Modifier.semantics { selected = chosen },
                    leadingIcon = if (choice == AiProvider.CUSTOM) {
                        { Icon(Icons.Outlined.Build, contentDescription = null) }
                    } else {
                        null
                    },
                    trailingIcon = if (chosen) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/**
 * The model, typed or picked from the list the key can use. The field's own arrow opens the list,
 * typing narrows it, and the last item enters a name manually. While the list is fetched for the
 * first time a small spinner shows in the field; a remembered list is there before that.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelField(
    model: String,
    lookup: ModelLookup,
    onType: (String) -> Unit,
    onPick: (String) -> Unit,
    onInfo: () -> Unit,
) {
    val models = (lookup as? ModelLookup.Done)?.models.orEmpty()
    var expanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // Typing narrows the list; the whole list is back once the text is one of the models.
    val shown = if (model.isBlank() || model in models) models else models.filter { model.lowercase() in it.lowercase() }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it && models.isNotEmpty() }) {
        ChatTextField(
            value = model,
            onValueChange = onType,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable).focusRequester(focusRequester),
            label = { Text(stringResource(R.string.ai_model)) },
            leadingIcon = { Icon(Icons.Outlined.Memory, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (lookup == ModelLookup.Running) {
                        CircularProgressIndicator(Modifier.size(UiSize.iconS), strokeWidth = UiSize.progressStroke)
                    }
                    InfoButton(onInfo)
                    if (models.isNotEmpty()) ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            singleLine = true,
            supportingText = {
                Text(
                    stringResource(
                        when (lookup) {
                            ModelLookup.Running -> R.string.ai_models_looking
                            is ModelLookup.Done -> if (models.isEmpty()) R.string.ai_models_none else R.string.ai_model_hint
                            ModelLookup.Idle -> R.string.ai_model_hint
                        },
                    ),
                )
            },
        )
        ExposedDropdownMenu(expanded = expanded && models.isNotEmpty(), onDismissRequest = { expanded = false }) {
            shown.forEach { name ->
                val chosen = name == model
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        expanded = false
                        if (!chosen) onPick(name)
                    },
                    modifier = Modifier.semantics { selected = chosen },
                    trailingIcon = if (chosen) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ai_model_manual)) },
                onClick = {
                    expanded = false
                    focusRequester.requestFocus()
                },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
            )
        }
    }
}
