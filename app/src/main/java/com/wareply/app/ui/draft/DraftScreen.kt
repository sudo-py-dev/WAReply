// Create a rule from plain words, laid out like a chat: the user types (or says) what the replies
// should do in a message box at the bottom, their own AI provider drafts the rules, and the rules
// open on a results page of their own, shown as the chat they would produce. Nothing is saved until
// the user adds them. The description goes only to the provider the user set up, under the user's
// own key. The call itself lives in AppViewModel, and one failed answer goes back for a single fix.
package com.wareply.app.ui.draft

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import com.wareply.app.R
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.DraftCall
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.AiProvider

/** The describe page: a short note on top, ideas to start from, and a message box with the style at the bottom. */
@Composable
fun DraftScreen(state: UiState, vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember(context) { AiPrefs(context) }
    val title = stringResource(R.string.draft_title)
    // Read on every visit: the setup steps send the user to the AI page and back.
    val endpoint = prefs.aiEndpoint
    val model = prefs.aiModel
    if (!AiDraft.ready(prefs.aiKey, endpoint, model)) {
        SubPage(title, vm::back, spacing = Space.m) { SetupSteps(vm) }
        return
    }
    val request = state.draftRequest
    val call = state.draftCall
    // Locked while the AI works, so what is shown matches what was asked.
    val editable = call != DraftCall.Running
    // The message box's own text is the one source while the page is open: typing, an idea and dictation all
    // change it, and the page state follows. Never the other way round, so a fast typist never loses a letter.
    val field = key(request.history) { rememberTextFieldState(request.description) }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { text -> vm.drafts.editRequest { it.copy(description = text) } } }
    val dictator = rememberDictator { spoken ->
        field.setTextAndPlaceCursorAtEnd(Dictation.append(field.text.toString(), spoken, AiDraft.MAX_DESCRIPTION))
    }
    LaunchedEffect(editable) { if (!editable) dictator.cancel() }
    val description = field.text.toString()
    val latestMessage = remember { BringIntoViewRequester() }
    SubPage(
        title,
        vm::back,
        spacing = Space.m,
        bottomBar = {
            Composer(
                field = field,
                style = request.style,
                editable = editable,
                retry = call is DraftCall.Failed,
                answering = request.history.isNotEmpty(),
                dictator = dictator,
                onStyle = { style -> vm.drafts.editRequest { it.copy(style = style) } },
                onSend = {
                    // The page state follows the box a frame later; a tap right after typing sends what is in the box.
                    vm.drafts.editRequest { it.copy(description = field.text.toString()) }
                    vm.drafts.generate()
                },
            )
        },
    ) {
        PrivacyNote(AiProvider.detect(endpoint).title.ifEmpty { endpoint }, model)
        AiBubble { BubbleText(stringResource(R.string.draft_intro)) }
        // Slides open and shut, so the chat below does not jump when the box is filled or cleared.
        AnimatedVisibility(
            visible = request.history.isEmpty() && editable && description.isBlank() && !dictator.listening,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Ideas { text -> field.setTextAndPlaceCursorAtEnd(text.take(AiDraft.MAX_DESCRIPTION)) }
        }
        request.history.forEach { exchange ->
            OutgoingBubble(AnnotatedString(exchange.message))
            AiBubble(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { BubbleText(exchange.question) }
        }
        if (request.history.isNotEmpty() && editable) {
            TextButton(onClick = vm.drafts::editOriginalDescription) {
                Text(stringResource(R.string.draft_edit_description))
            }
        }
        when (call) {
            DraftCall.Running -> {
                // What was sent, as the user's own message; the box below is locked until the answer comes.
                OutgoingBubble(AnnotatedString(description))
                // The AI "typing", as in a chat app, with how long it may take in small text under the bubble.
                val working = stringResource(R.string.draft_working)
                Column(
                    Modifier.clearAndSetSemantics {
                        contentDescription = working
                        liveRegion = LiveRegionMode.Polite
                    },
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    AiBubble { TypingDots() }
                    Text(
                        working,
                        Modifier.padding(start = UiSize.avatar + Space.s),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is DraftCall.Failed -> AiBubble(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(UiSize.iconM),
                    )
                    Text(failureText(call.failure), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }

            DraftCall.Idle -> Unit
        }
        Spacer(Modifier.height(UiSize.hairline).bringIntoViewRequester(latestMessage))
        LaunchedEffect(call, request.history) {
            if (call != DraftCall.Idle || request.history.isNotEmpty()) latestMessage.bringIntoView()
        }
    }
}
