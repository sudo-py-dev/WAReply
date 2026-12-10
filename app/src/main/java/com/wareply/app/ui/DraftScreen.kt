// Create a rule from plain words: the user describes the replies they want, their own AI provider
// drafts the rules, and nothing is saved until the user reviews them. The description goes only to
// the provider the user set up, under the user's own key. One failed answer goes back for a single
// fix before giving up.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleTree
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiProvider
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.WebClient

/** What the AI call is doing: nothing, asking, or a failure the user can act on. Rules wait in [UiState.pendingDraft]. */
private sealed interface DraftCall {
    data object Idle : DraftCall
    data object Running : DraftCall
    data class Failed(val error: DraftError) : DraftCall
}

private enum class DraftError { KEY, MODEL_OR_ADDRESS, LIMIT, SERVER, OFFLINE, ANSWER, READ, EMPTY, PROBLEMS, TOO_MANY }

@Composable
fun DraftScreen(state: UiState, vm: AppViewModel) {
    val prefs = AppPrefs(LocalContext.current)
    var description by rememberSaveable { mutableStateOf("") }
    var call by remember { mutableStateOf<DraftCall>(DraftCall.Idle) }
    val worker = remember { SafeWorker() }
    val draft = state.pendingDraft
    SubPage(stringResource(R.string.draft_title), vm::back, spacing = Space.m) {
        val key = prefs.aiKey
        val endpoint = prefs.aiEndpoint
        val model = prefs.aiModel
        if (!AiReply.ready(key, endpoint, model, "draft")) {
            SetupSteps(vm)
            return@SubPage
        }
        Hint(stringResource(R.string.draft_intro))
        Hint(
            stringResource(
                R.string.draft_using,
                AiProvider.detect(endpoint).title.ifEmpty { endpoint },
                model,
            ) + " " + stringResource(R.string.draft_privacy),
        )
        ChatTextField(
            value = description,
            onValueChange = { if (it.length <= AiDraft.MAX_DESCRIPTION) description = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.draft_field)) },
            placeholder = { Text(stringResource(R.string.draft_example)) },
            minLines = 3,
            enabled = call != DraftCall.Running,
        )
        when (val current = call) {
            DraftCall.Running -> Row(
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
                Text(stringResource(R.string.draft_working), style = MaterialTheme.typography.bodyMedium)
            }

            is DraftCall.Failed -> Text(
                errorText(current.error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )

            DraftCall.Idle -> Unit
        }
        if (draft == null) {
            Button(
                onClick = {
                    call = DraftCall.Running
                    val existing = state.settings.rules.size
                    val ask = description
                    worker.run(DraftCall.Failed(DraftError.OFFLINE), { generate(endpoint, key, model, ask, existing) }) { result ->
                        when (result) {
                            is DraftResult.Ready -> {
                                call = DraftCall.Idle
                                vm.offerDraft(result.rules)
                            }

                            is DraftResult.Failed -> call = DraftCall.Failed(result.error)
                        }
                    }
                },
                enabled = description.isNotBlank() && call != DraftCall.Running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.draft_generate))
            }
        } else {
            ReviewList(draft, vm)
        }
    }
}

/** The result of one describe-and-generate run, retry included. */
private sealed interface DraftResult {
    class Ready(val rules: List<Rule>) : DraftResult
    class Failed(val error: DraftError) : DraftResult
}

/** Blocking. Asks the provider, and on an unusable answer sends the reason back once for a fix. Never throws. */
private fun generate(endpoint: String, key: String, model: String, description: String, existing: Int): DraftResult {
    var retry: AiDraft.Retry? = null
    while (true) {
        val body = AiDraft.requestBody(model, description, endpoint, retry)
        val raw = WebClient.probeRaw(endpoint, key, body)
        val answer = raw.body?.let { AiDraft.parse(it, endpoint) }
        AiReply.problem(AiReply.Probe(raw.code, answer, raw.invalidKey))?.let { return DraftResult.Failed(it.toError()) }
        when (val result = AiDraft.read(answer.orEmpty(), existing)) {
            is AiDraft.Result.Ready -> return DraftResult.Ready(result.rules)

            is AiDraft.Result.Failed -> {
                if (retry != null) return DraftResult.Failed(result.reason.toError())
                retry = AiDraft.Retry(answer.orEmpty(), result.feedback)
            }
        }
    }
}

private fun AiReply.Problem.toError(): DraftError = when (this) {
    AiReply.Problem.KEY -> DraftError.KEY
    AiReply.Problem.MODEL_OR_ADDRESS -> DraftError.MODEL_OR_ADDRESS
    AiReply.Problem.LIMIT -> DraftError.LIMIT
    AiReply.Problem.SERVER -> DraftError.SERVER
    AiReply.Problem.OFFLINE -> DraftError.OFFLINE
    AiReply.Problem.ANSWER -> DraftError.ANSWER
}

private fun AiDraft.Reason.toError(): DraftError = when (this) {
    AiDraft.Reason.EMPTY -> DraftError.EMPTY
    AiDraft.Reason.NOT_JSON, AiDraft.Reason.INVALID -> DraftError.READ
    AiDraft.Reason.TOO_MANY -> DraftError.TOO_MANY
    AiDraft.Reason.PROBLEMS -> DraftError.PROBLEMS
}

@Composable
private fun errorText(error: DraftError): String = when (error) {
    DraftError.KEY -> stringResource(R.string.ai_test_key)
    DraftError.MODEL_OR_ADDRESS -> stringResource(R.string.ai_test_model)
    DraftError.LIMIT -> stringResource(R.string.ai_test_limit)
    DraftError.SERVER -> stringResource(R.string.ai_test_server)
    DraftError.OFFLINE -> stringResource(R.string.ai_test_offline)
    DraftError.ANSWER, DraftError.READ -> stringResource(R.string.draft_failed_read)
    DraftError.EMPTY -> stringResource(R.string.draft_failed_empty)
    DraftError.PROBLEMS -> stringResource(R.string.draft_failed_problems)
    DraftError.TOO_MANY -> pluralStringResource(R.plurals.restore_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
}

/** The rules the AI made, for review. Follow-ups sit under their parent; each card can be dropped. */
@Composable
private fun ReviewList(draft: List<Rule>, vm: AppViewModel) {
    Hint(stringResource(R.string.draft_review_note))
    RuleTree.children(draft, null).forEach { rule -> DraftCard(draft, rule, depth = 0, vm = vm) }
    Button(onClick = vm::saveDraft, modifier = Modifier.fillMaxWidth()) {
        Text(pluralStringResource(R.plurals.draft_add, draft.size, draft.size))
    }
    TextButton(onClick = vm::dismissDraft, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.draft_discard))
    }
}

@Composable
private fun DraftCard(draft: List<Rule>, rule: Rule, depth: Int, vm: AppViewModel) {
    CardSurface(Modifier.padding(start = Space.l * depth)) {
        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rule.name.ifBlank { rule.trigger.take(Rule.MAX_NAME) },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.off), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = { vm.removeDraftRule(rule.id) }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.draft_remove_rule))
                }
            }
            if (rule.trigger.isNotBlank()) {
                Text(rule.trigger, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            rule.replies.firstOrNull { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    RuleTree.children(draft, rule.id).forEach { DraftCard(draft, it, depth = depth + 1, vm = vm) }
}

/** The steps to set up an AI key, shown until one is in place. */
@Composable
private fun SetupSteps(vm: AppViewModel) {
    SectionCard(stringResource(R.string.draft_no_key_title)) {
        Text(stringResource(R.string.draft_no_key_intro), style = MaterialTheme.typography.bodyMedium)
        SetupStep(Icons.Outlined.Language, stringResource(R.string.draft_no_key_step1))
        SetupStep(Icons.Outlined.Key, stringResource(R.string.draft_no_key_step2))
        SetupStep(Icons.Outlined.Memory, stringResource(R.string.draft_no_key_step3))
        Button(onClick = { vm.openScreen(Page.AI) }, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
            Text(stringResource(R.string.draft_no_key_open))
        }
    }
    Hint(stringResource(R.string.draft_no_key_note))
}

@Composable
private fun SetupStep(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
