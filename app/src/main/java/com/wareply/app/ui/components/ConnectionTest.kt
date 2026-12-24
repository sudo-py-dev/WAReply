// The Test button on the online reply pages, and the line that says what it found.
package com.wareply.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** A connection test: not started, waiting for the answer, or finished with [Done.result]. */
internal sealed interface ConnectionTest<out T> {
    data object Idle : ConnectionTest<Nothing>
    data object Running : ConnectionTest<Nothing>
    data class Done<T>(val result: T) : ConnectionTest<T>
}

@Composable
internal fun TestButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget)) {
        Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(label)
    }
}

/** What [test] is doing or found; nothing before the first test. [finding] turns a finished test into the line to show. */
@Composable
internal fun <T> TestStatus(test: ConnectionTest<T>, finding: @Composable (T) -> TestFinding) {
    when (test) {
        ConnectionTest.Idle -> Unit

        ConnectionTest.Running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
            Text(stringResource(R.string.ai_testing), style = MaterialTheme.typography.bodyMedium)
        }

        is ConnectionTest.Done -> {
            val (ok, text, detail) = finding(test.result)
            val colors = MaterialTheme.colorScheme
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Icon(
                        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) colors.primary else colors.error,
                    )
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
                detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            }
        }
    }
}

/** Whether the test worked, what to tell the user, and the answer that came back when there is one to show. */
internal data class TestFinding(val ok: Boolean, val text: String, val detail: String? = null)
