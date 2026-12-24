// Reviews the rules the AI wrote before any of them is saved.
package com.wareply.app.ui.draft

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.rules.RuleTree
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.DraftCall
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.LocalTonalCards
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** The results page: every drafted rule as the chat it would produce, with Add and Change description at the bottom. */
@Composable
fun DraftResultScreen(state: UiState, vm: AppViewModel) {
    // Empty only while this page animates away after the rules were saved or dropped.
    val draft = state.pendingDraft.orEmpty()
    val failure = (state.draftCall as? DraftCall.Failed)?.failure
    SubPage(
        pluralStringResource(R.plurals.draft_review_title, draft.size, draft.size),
        vm::back,
        spacing = Space.m,
        bottomBar = {
            BottomStrip {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.s),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Same height side by side: the plain action beside the main one.
                    val height = Modifier.heightIn(min = UiSize.touchTarget + Space.s)
                    OutlinedButton(onClick = vm::back, modifier = Modifier.weight(1f).then(height)) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.draft_change), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(onClick = vm.drafts::save, enabled = draft.isNotEmpty(), modifier = Modifier.weight(1f).then(height)) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(pluralStringResource(R.plurals.draft_add, draft.size, draft.size), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
    ) {
        Hint(stringResource(R.string.draft_review_note))
        if (failure != null) {
            Text(
                failureText(failure),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        CompositionLocalProvider(LocalTonalCards provides true) {
            RuleTree.children(draft, null).forEach { rule -> DraftCard(draft, rule, depth = 0, vm = vm) }
        }
    }
}
