// What Home shows before the first rule, and the buttons that start one.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.WizardGoal
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.wizard.StarterChoices

/** A large green rounded square with a dark plus, the one way to start a rule. */
@Composable
internal fun NewRuleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.size(60.dp),
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_rule), modifier = Modifier.size(UiSize.iconL))
    }
}

/** The smaller, quieter button above [NewRuleButton]: describe a rule in words and the AI drafts it. */
@Composable
internal fun DraftRuleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.size(UiSize.touchTarget),
    ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = stringResource(R.string.draft_button), modifier = Modifier.size(UiSize.iconM))
    }
}

/**
 * The empty rule list: one heading with the kinds of rule to start from. Each choice opens the
 * wizard at its next question. Quiet links under it describe a rule for the AI or open the full editor on a blank rule.
 */
@Composable
internal fun FirstRule(onGoal: (WizardGoal) -> Unit, onBlank: () -> Unit, onDescribe: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        CardSurface {
            Column(Modifier.fillMaxWidth().padding(top = Space.s)) {
                Text(
                    stringResource(R.string.setup_rule),
                    Modifier.padding(horizontal = Space.l, vertical = Space.s).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                StarterChoices(onGoal, onBlank, onDescribe)
            }
        }
    }
}
