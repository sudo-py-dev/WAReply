// Rows for settings: one that opens something, and one with a switch.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/**
 * One settings row: an icon, a title, an optional line under it, and whatever sits at the end
 * (a switch, a button or a chevron). Rows with [onClick] are tappable as a whole.
 */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
    accent: Accent = Accent.ORGANIZE,
    stateDescription: String? = null,
    trailing: @Composable () -> Unit = { if (onClick != null) Chevron() },
) {
    val rowModifier = if (stateDescription == null) {
        Modifier
    } else {
        Modifier.semantics { this.stateDescription = stateDescription }
    }
    RowLayout(
        icon, title, supporting,
        if (onClick != null) rowModifier.clickable(role = Role.Button, onClick = onClick) else rowModifier,
        accent,
        trailing = trailing,
    )
}

@Composable
private fun RowLayout(
    icon: ImageVector,
    title: String,
    supporting: String?,
    modifier: Modifier = Modifier,
    accent: Accent,
    horizontalPadding: Dp = Space.l,
    leading: @Composable () -> Unit = { AccentIcon(icon, accent) },
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = UiSize.listRowMinHeight).padding(horizontal = horizontalPadding, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            supporting?.let {
                Text(
                    it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

@Composable
fun Chevron() {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A row whose switch is the whole row, so the target is large and TalkBack reads one control. */
@Composable
fun SwitchRow(
    icon: ImageVector,
    title: String,
    supporting: String?,
    checked: Boolean,
    enabled: Boolean = true,
    horizontalPadding: Dp = Space.l,
    leading: @Composable () -> Unit = { AccentIcon(icon, Accent.ACTION) },
    onChange: (Boolean) -> Unit,
) {
    RowLayout(
        icon, title, supporting, Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        accent = Accent.ACTION, horizontalPadding = horizontalPadding, leading = leading,
    ) {
        ChatSwitch(checked, enabled = enabled)
    }
}
