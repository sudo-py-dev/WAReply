// Search and filter above a long rule list.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleSearch
import com.wareply.app.ui.components.SearchField
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

@Composable
internal fun NoRulesMatch(onShowAll: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.no_rules_match),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onShowAll) { Text(stringResource(R.string.show_all_rules)) }
    }
}

/** A search field and an on/off filter for the rule list. */
@Composable
internal fun SearchBar(
    query: String,
    filter: RuleSearch.Filter,
    onQuery: (String) -> Unit,
    onFilter: (RuleSearch.Filter) -> Unit,
) {
    var filterOpen by remember { mutableStateOf(false) }
    val filterLabel = stringResource(filter.label())
    val active = filter != RuleSearch.Filter.ALL
    SearchField(
        value = query,
        onValueChange = { onQuery(it.take(Rule.MAX_TRIGGER)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_rules)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                    }
                }
                Box {
                    IconButton(
                        onClick = { filterOpen = true },
                        modifier = Modifier.semantics { stateDescription = filterLabel },
                        shape = MaterialTheme.shapes.medium,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            contentColor = if (active) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ),
                    ) {
                        Icon(Icons.Filled.FilterList, contentDescription = stringResource(R.string.filter_rules))
                    }
                    DropdownMenu(
                        shape = MaterialTheme.shapes.small,
                        expanded = filterOpen, onDismissRequest = { filterOpen = false },
                    ) {
                        RuleSearch.Filter.entries.forEach { option ->
                            val checked = filter == option
                            DropdownMenuItem(
                                text = { Text(stringResource(option.label())) },
                                modifier = Modifier.semantics { selected = checked },
                                leadingIcon = {
                                    Box(Modifier.size(UiSize.iconL)) {
                                        if (checked) Icon(Icons.Filled.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    onFilter(option)
                                    filterOpen = false
                                },
                            )
                        }
                    }
                }
            }
        },
    )
}

internal fun RuleSearch.Filter.label(): Int = when (this) {
    RuleSearch.Filter.ALL -> R.string.filter_all
    RuleSearch.Filter.ON -> R.string.filter_on
    RuleSearch.Filter.OFF -> R.string.filter_off
}
