// Notices above the rule list: an update, missing access and hidden background work.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.wareply.app.R
import com.wareply.app.ui.components.ltr
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.Updates

/**
 * Stays at the top of the rule list while a newer version is waiting, so closing the update dialog
 * doesn't hide it. The button reopens that dialog, which downloads, checks and installs.
 */
@Composable
internal fun UpdateBanner() {
    val release = Updates.release ?: return
    val colors = MaterialTheme.colorScheme
    val version = ltr(release.version.toString())
    val ready = Updates.status == Updates.Status.READY
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Row(
            Modifier.fillMaxWidth().padding(start = Space.l, end = Space.m, top = Space.m, bottom = Space.m),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.SystemUpdate, contentDescription = null)
            Text(
                stringResource(if (ready) R.string.update_ready else R.string.update_available, version),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            FilledTonalButton(
                onClick = Updates::showPrompt,
                contentPadding = UiSize.buttonPadding,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            ) { Text(stringResource(if (ready) R.string.update_install else R.string.update_now)) }
        }
    }
}

@Composable
internal fun AccessBanner(openAccessSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.tertiaryContainer) {
        Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.NotificationsOff, contentDescription = null)
                Text(stringResource(R.string.access_title), style = MaterialTheme.typography.titleMedium)
            }
            FilledTonalButton(
                contentPadding = UiSize.buttonPadding,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.tertiary,
                    contentColor = colors.onTertiary,
                ),
                onClick = openAccessSettings,
            ) { Text(stringResource(R.string.access_allow)) }
        }
    }
}

/** An in-app prompt; Android controls the appearance of its system permission dialog. */
@Composable
internal fun BackgroundNotificationBanner(allowBackgroundNotification: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.tertiaryContainer) {
        Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(stringResource(R.string.background_replies_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.background_replies_info), style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
                contentPadding = UiSize.buttonPadding,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.tertiary, contentColor = colors.onTertiary),
                onClick = allowBackgroundNotification,
            ) { Text(stringResource(R.string.background_replies_allow), textAlign = TextAlign.Center) }
        }
    }
}
