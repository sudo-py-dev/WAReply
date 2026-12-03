// The privacy policy and the open-source licenses, both readable offline inside the app.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.R
import com.wareply.app.rules.ReplyLog
import com.wareply.app.ui.theme.Space
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val sections = listOf(
        R.string.privacy_summary_title to R.string.privacy_summary,
        R.string.privacy_read_title to R.string.privacy_read,
        R.string.privacy_stored_title to R.string.privacy_stored,
        // Only the github flavor has internet access, and only to check for updates.
        R.string.privacy_network_title to
            if (com.wareply.app.update.Updates.enabled) R.string.privacy_network_github else R.string.privacy_network_none,
        R.string.crash_reports to R.string.crash_privacy,
        R.string.privacy_control_title to R.string.privacy_control,
    )
    val logLimit = pluralStringResource(R.plurals.stats_messages_count, ReplyLog.MAX_ENTRIES, ReplyLog.MAX_ENTRIES)
    SubPage(stringResource(R.string.privacy_policy), onBack) {
        sections.forEach { (title, body) ->
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(Space.l)) {
                    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (body == R.string.privacy_stored) stringResource(body, logLimit) else stringResource(body),
                        Modifier.padding(top = Space.s),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** A library WAReply ships, with its license. */
private data class Library(val name: String, val author: String, val license: String, @param:RawRes val text: Int)

private val libraries = listOf(
    Library("WAReply", "sudo-py-dev", "MIT", R.raw.license_mit),
    Library("Jetpack Compose and Material 3", "The Android Open Source Project", "Apache 2.0", R.raw.license_apache),
    Library("AndroidX Core, Activity and Lifecycle", "The Android Open Source Project", "Apache 2.0", R.raw.license_apache),
    Library("Kotlin and kotlinx.serialization", "JetBrains", "Apache 2.0", R.raw.license_apache),
    Library("RE2/J", "Google and The Go Authors", "BSD 3-Clause (Go)", R.raw.license_go),
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    SubPage(stringResource(R.string.licenses), onBack) {
        Text(stringResource(R.string.licenses_info), Modifier.padding(horizontal = Space.l, vertical = Space.s),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RowGroup(
            libraries.mapIndexed { index, library ->
                @Composable {
                    SettingRow(Icons.Outlined.Description, library.name, "${library.author} · ${library.license}",
                        onClick = { open = index })
                }
            },
        )
    }
    open?.let { index -> LicenseSheet(libraries[index]) { open = null } }
}

@Composable
private fun LicenseSheet(library: Library, onDismiss: () -> Unit) {
    val resources = LocalResources.current
    val text by produceState<String?>(null, library.text) {
        value = withContext(Dispatchers.IO) {
            try {
                reflow(resources.openRawResource(library.text).bufferedReader().use { it.readText() })
            } catch (_: IOException) {
                ""
            }
        }
    }
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Space.xl, vertical = Space.s)) {
            Text(library.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(library.license, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            // License texts are English legal text, always left to right.
            Text(
                text.orEmpty(),
                Modifier.padding(top = Space.l, bottom = Space.l),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * License files wrap lines at 80 columns for terminals. Joins each paragraph into one line so the
 * screen wraps it cleanly, keeping blank lines between paragraphs.
 */
internal fun reflow(text: String): String =
    text.replace("\r\n", "\n")
        .split(Regex("\n\\s*\n"))
        .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n\n")
