// The privacy policy and the open-source licenses, both readable offline inside the app.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.rules.ReplyLog
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.GitHubUpdates
import com.wareply.app.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun AboutScreen(vm: AppViewModel) {
    val context = LocalContext.current
    SubPage(stringResource(R.string.about), vm::back) {
        TonalPanel {
            Row(
                Modifier.fillMaxWidth().padding(Space.m), horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.ic_wareply), contentDescription = null, modifier = Modifier.size(UiSize.logo))
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(stringResource(R.string.app_name), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Hint(stringResource(R.string.version_value, ltr(BuildConfig.VERSION_NAME), stringResource(flavorName())))
                }
            }
        }
        RowGroup(
            listOf(
                { SettingRow(Icons.Outlined.PrivacyTip, stringResource(R.string.privacy_policy), onClick = { vm.openScreen(Page.PRIVACY) }) },
                { SettingRow(Icons.Outlined.Description, stringResource(R.string.licenses), onClick = { vm.openScreen(Page.LICENSES) }) },
                {
                    SettingRow(
                        Icons.Outlined.BugReport, stringResource(R.string.crash_reports),
                        onClick = { vm.openScreen(Page.CRASH_REPORT) }, accent = Accent.HIGHLIGHT,
                    )
                },
                {
                    SettingRow(
                        Icons.Outlined.Code, stringResource(R.string.source_code),
                        onClick = { openLink(context, "https://github.com/${GitHubUpdates.REPO}") },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    }
                },
            ),
        )
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val logLimit = pluralStringResource(R.plurals.stats_messages_count, ReplyLog.MAX_ENTRIES, ReplyLog.MAX_ENTRIES)
    SubPage(stringResource(R.string.privacy_policy), onBack) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
            Row(
                Modifier.fillMaxWidth().padding(Space.m),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.PrivacyTip, contentDescription = null)
                Text(stringResource(R.string.privacy_summary), style = MaterialTheme.typography.bodyLarge)
            }
        }
        StepCard(
            1, stringResource(R.string.privacy_read_title),
            action = { Icon(Icons.Outlined.NotificationsNone, contentDescription = null) },
        ) {
            Hint(stringResource(R.string.privacy_read))
        }
        StepCard(
            2, stringResource(R.string.privacy_stored_title), accent = Accent.ORGANIZE,
            action = { Icon(Icons.Outlined.Storage, contentDescription = null) },
        ) {
            Hint(stringResource(R.string.privacy_stored, logLimit))
            PrivacyFact(stringResource(R.string.crash_reports), stringResource(R.string.crash_privacy))
        }
        StepCard(
            3, stringResource(R.string.privacy_network_title), accent = Accent.HIGHLIGHT,
            action = { Icon(Icons.Outlined.Language, contentDescription = null) },
        ) {
            // Internet is only for the services below and, in the GitHub build, update checks.
            Hint(stringResource(if (Updates.enabled) R.string.privacy_network_github else R.string.privacy_network_store))
            PrivacyFact(stringResource(R.string.privacy_web_title), stringResource(R.string.privacy_web))
            PrivacyFact(stringResource(R.string.privacy_ai_title), stringResource(R.string.privacy_ai))
            PrivacyFact(stringResource(R.string.privacy_sheets_title), stringResource(R.string.privacy_sheets))
            PrivacyFact(stringResource(R.string.privacy_webhook_title), stringResource(R.string.privacy_webhook))
        }
        StepCard(
            4, stringResource(R.string.privacy_control_title),
            action = { Icon(Icons.Outlined.Tune, contentDescription = null) },
        ) {
            Hint(stringResource(R.string.privacy_control))
        }
    }
}

@Composable
private fun PrivacyFact(label: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Hint(detail)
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
        Text(
            stringResource(R.string.licenses_info), Modifier.padding(horizontal = Space.l, vertical = Space.s),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RowGroup(
            libraries.mapIndexed { index, library ->
                @Composable {
                    SettingRow(
                        Icons.Outlined.Description, library.name, "${library.author} · ${library.license}",
                        onClick = { open = index },
                    )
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
