// Names, descriptions and icons for the ways a rule matches, and the sheet that asks for one.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.rules.MatchType

/** Asks how the keywords are compared with the message. */
@Composable
internal fun MatchTypeSheet(selected: MatchType, onDismiss: () -> Unit, onSelect: (MatchType) -> Unit) = OptionSheet(
    title = stringResource(R.string.match_question),
    options = MatchType.entries.map { type ->
        SheetOption(type, stringResource(type.label()), stringResource(type.description()), type.icon())
    },
    selected = selected,
    onDismiss = onDismiss,
    onSelect = onSelect,
)

internal fun MatchType.icon(): ImageVector = when (this) {
    MatchType.EXACT -> Icons.Outlined.Adjust
    MatchType.CONTAINS -> Icons.Outlined.FindInPage
    MatchType.STARTS_WITH -> Icons.AutoMirrored.Outlined.ShortText
    MatchType.ENDS_WITH -> Icons.AutoMirrored.Outlined.LastPage
    MatchType.WILDCARD -> Icons.Outlined.StarOutline
    MatchType.SIMILAR -> Icons.Outlined.Spellcheck
    MatchType.REGEX -> Icons.Outlined.Functions
}

fun MatchType.label(): Int = when (this) {
    MatchType.EXACT -> R.string.match_exact
    MatchType.CONTAINS -> R.string.match_contains
    MatchType.STARTS_WITH -> R.string.match_starts
    MatchType.ENDS_WITH -> R.string.match_ends
    MatchType.WILDCARD -> R.string.match_wildcard
    MatchType.SIMILAR -> R.string.match_similar
    MatchType.REGEX -> R.string.match_regex
}

fun MatchType.description(): Int = when (this) {
    MatchType.EXACT -> R.string.match_exact_info
    MatchType.CONTAINS -> R.string.match_contains_info
    MatchType.STARTS_WITH -> R.string.match_starts_info
    MatchType.ENDS_WITH -> R.string.match_ends_info
    MatchType.WILDCARD -> R.string.match_wildcard_info
    MatchType.SIMILAR -> R.string.match_similar_info
    MatchType.REGEX -> R.string.match_regex_info
}
