// Type a message and see at once whether the rule would match it.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.wareply.app.R
import com.wareply.app.rules.MatchResult
import com.wareply.app.rules.Rule
import com.wareply.app.rules.TextMatcher
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.FieldIconButton
import com.wareply.app.ui.components.label
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** A scratch message checked live against the rule's keywords; nothing typed here is saved. */
@Composable
internal fun TriggerTest(rule: Rule, sample: String, onSample: (String) -> Unit, modifier: Modifier, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val result = if (sample.isBlank()) null else TextMatcher.matchesText(rule, sample)
    val score = if (sample.isBlank()) null else TextMatcher.closestSimilarity(rule, sample)
    ChatTextField(
        value = sample,
        onValueChange = onSample,
        modifier = modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.try_message)) },
        placeholder = { Text(stringResource(R.string.try_message_placeholder)) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Science, contentDescription = null) },
        trailingIcon = { FieldIconButton(Icons.Outlined.Close, stringResource(R.string.close_test), onClick = onClose) },
        isError = result == MatchResult.INVALID,
        supportingText = result?.let {
            {
                val matched = it == MatchResult.MATCH
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        if (matched) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
                        contentDescription = null,
                        modifier = Modifier.size(UiSize.iconXs),
                        tint = if (matched) colors.primary else LocalContentColor.current,
                    )
                    Text(
                        stringResource(
                            when (it) {
                                MatchResult.MATCH -> R.string.matched
                                MatchResult.NO_MATCH -> R.string.no_match
                                MatchResult.INVALID -> R.string.trigger_invalid
                            },
                        ),
                        color = if (matched) colors.primary else Color.Unspecified,
                    )
                    if (score != null) {
                        val needed = rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY)
                        Text(stringResource(R.string.similarity_score, score, needed))
                    }
                }
            }
        },
    )
}
