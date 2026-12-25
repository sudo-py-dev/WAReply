// Texts around the describe-a-rule chat: where the words go, how to set up AI, and what went wrong.
package com.wareply.app.ui.draft

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.InfoRow
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft

@Composable
internal fun failureText(failure: AiDraft.Failure): String = when (failure) {
    AiDraft.Failure.KEY -> stringResource(R.string.ai_test_key)
    AiDraft.Failure.MODEL_OR_ADDRESS -> stringResource(R.string.ai_test_model)
    AiDraft.Failure.LIMIT -> stringResource(R.string.ai_test_limit)
    AiDraft.Failure.SERVER -> stringResource(R.string.ai_test_server)
    AiDraft.Failure.OFFLINE -> stringResource(R.string.draft_failed_offline)
    AiDraft.Failure.READ -> stringResource(R.string.draft_failed_read)
    AiDraft.Failure.EMPTY -> stringResource(R.string.draft_failed_empty)
    AiDraft.Failure.PROBLEMS -> stringResource(R.string.draft_failed_problems)
    AiDraft.Failure.INCOMPLETE_MENU -> stringResource(R.string.draft_incomplete_menu)
    AiDraft.Failure.TOO_MANY -> pluralStringResource(R.plurals.draft_failed_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
}

/** Where the description goes: a small, quiet note centered at the top of the chat, set apart from the bubbles. */
@Composable
internal fun PrivacyNote(provider: String, model: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = Space.xl), contentAlignment = Alignment.Center) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = Color.Transparent,
            border = BorderStroke(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                Modifier.padding(horizontal = Space.m, vertical = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconXs))
                Text(
                    stringResource(R.string.draft_using, provider, model) + " " + stringResource(R.string.draft_privacy),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The steps to set up an AI key, shown until one is in place. */
@Composable
internal fun SetupSteps(vm: AppViewModel) {
    SectionCard(stringResource(R.string.draft_no_key_title)) {
        Text(stringResource(R.string.draft_no_key_intro), style = MaterialTheme.typography.bodyMedium)
        InfoRow(Icons.Outlined.Language, stringResource(R.string.draft_no_key_step1))
        InfoRow(Icons.Outlined.Key, stringResource(R.string.draft_no_key_step2))
        InfoRow(Icons.Outlined.Memory, stringResource(R.string.draft_no_key_step3))
        Button(onClick = { vm.openScreen(Page.AI) }, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
            Text(stringResource(R.string.draft_no_key_open))
        }
    }
    Hint(stringResource(R.string.draft_no_key_note))
}
