// Short texts beside or under controls: hints, facts, empty lists and toasts.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import com.wareply.app.R
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlinx.coroutines.delay

/** A short fact beside its icon, such as one step of how something works. */
@Composable
internal fun InfoRow(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A short explanation under a control. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A short explanation that ends in a "More" link, which opens a longer one titled [title]. The link is part of the line. */
@Composable
fun HintRow(text: String, title: String, help: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val more = stringResource(R.string.hint_more)
    val link = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Text(
        buildAnnotatedString {
            append(text)
            append(" ")
            withStyle(link) { append(more) }
        },
        modifier.fillMaxWidth().clickable(onClickLabel = more, role = Role.Button) { open = true },
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (open) InfoSheet(title, listOf(help), onDismiss = { open = false })
}

/** A quiet empty state inside a list screen: an icon next to a short explanation. */
@Composable
fun EmptyNote(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        AccentIcon(icon, Accent.ORGANIZE)
        Hint(text, Modifier.weight(1f))
    }
}

private const val TOAST_MILLIS = 5_000L

// Toasts leave after five seconds, or as soon as they are swiped away either direction.
@Composable
fun ToastHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        val swipe = rememberSwipeToDismissBoxState()
        LaunchedEffect(data) {
            delay(TOAST_MILLIS)
            data.dismiss()
        }
        LaunchedEffect(swipe.currentValue) {
            if (swipe.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss()
        }
        SwipeToDismissBox(state = swipe, backgroundContent = {}) { Snackbar(data) }
    }
}
