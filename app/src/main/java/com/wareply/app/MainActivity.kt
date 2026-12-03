// Hosts reply settings and the rule library.
package com.wareply.app

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var accessGranted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = RuleStore(applicationContext)
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) darkColorScheme(
                primary = Color(0xFF8FD9BC),
                primaryContainer = Color(0xFF164E40),
                onPrimaryContainer = Color(0xFFB4F1DB),
                background = Color(0xFF101815),
                surface = Color(0xFF17211D),
            ) else lightColorScheme(
                primary = Color(0xFF146B52),
                primaryContainer = Color(0xFFCEF1E2),
                onPrimaryContainer = Color(0xFF124738),
                background = Color(0xFFF5F8F6),
                surface = Color(0xFFFDFEFD),
            )
            MaterialTheme(colorScheme = scheme) {
                RuleScreen(store, accessGranted) {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accessGranted = getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, ReplyListener::class.java))
    }
}

@Composable
private fun RuleScreen(store: RuleStore, accessGranted: Boolean, openSettings: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Int?>(null) }
    var saved by remember { mutableStateOf<RuleSettings?>(null) }
    var feedback by remember { mutableStateOf<Int?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(store) {
        saved = withContext(Dispatchers.IO) { store.read() }
    }

    fun persist(settings: RuleSettings, onSaved: () -> Unit = {}) {
        working = true
        scope.launch {
            try {
                val success = withContext(Dispatchers.IO) { store.save(settings) }
                if (success) {
                    saved = settings
                    onSaved()
                }
                feedback = if (success) R.string.saved else R.string.save_failed
            } finally {
                working = false
            }
        }
    }

    val active = saved
    val editor = editing
    BackHandler(editor != null) { if (!working) editing = null }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (editor != null && active != null) {
                RuleEditor(active.rules.getOrNull(editor), working, feedback, onCancel = {
                    editing = null
                    feedback = null
                }) { rule ->
                    val rules = active.rules.toMutableList()
                    if (editor == -1) rules.add(rule) else rules[editor] = rule
                    persist(active.copy(rules = rules)) { editing = null }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                        Text(stringResource(R.string.dashboard_subtitle), style = MaterialTheme.typography.bodyLarge)
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val automation = stringResource(R.string.automation)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(automation, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                    Switch(
                                        checked = active?.enabled == true,
                                        onCheckedChange = { checked ->
                                            if (active != null) persist(active.copy(enabled = checked))
                                        },
                                        enabled = !working && active != null &&
                                            (active.enabled || (accessGranted && active.rules.isNotEmpty())),
                                        modifier = Modifier.semantics { contentDescription = automation },
                                    )
                                }
                                Text(stringResource(if (accessGranted) R.string.access_granted else R.string.access_needed))
                                TextButton(onClick = openSettings) { Text(stringResource(R.string.settings)) }
                            }
                        }
                    }
                    item {
                        Text(stringResource(R.string.rules_title), style = MaterialTheme.typography.headlineSmall)
                        if (active?.rules?.isEmpty() == true) Text(stringResource(R.string.rules_empty))
                        Button(
                            enabled = active != null && active.rules.size < ReplyRule.MAX_RULES && !working,
                            onClick = { feedback = null; editing = -1 },
                        ) { Text(stringResource(R.string.new_rule)) }
                        if (active?.rules?.size == ReplyRule.MAX_RULES) Text(stringResource(R.string.rule_limit))
                        feedback?.let { Feedback(it) }
                    }
                    itemsIndexed(active?.rules.orEmpty()) { index, rule ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(rule.audience.label), style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary)
                                if (rule.target.isNotEmpty()) {
                                    Text(rule.target, style = MaterialTheme.typography.titleMedium.copy(
                                        textDirection = if (rule.audience == Audience.NUMBER) TextDirection.Ltr
                                            else TextDirection.Content,
                                    ))
                                }
                                Text(rule.pattern, style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(rule.reply, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row {
                                    TextButton(enabled = !working, onClick = { feedback = null; editing = index }) {
                                        Text(stringResource(R.string.edit_rule))
                                    }
                                    TextButton(enabled = !working, onClick = { feedback = null; deleting = index }) {
                                        Text(stringResource(R.string.delete_rule))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val removal = deleting
        if (removal != null && active != null) {
            AlertDialog(
                onDismissRequest = { if (!working) deleting = null },
                title = { Text(stringResource(R.string.delete_confirm)) },
                text = { feedback?.let { Feedback(it) } },
                confirmButton = {
                    TextButton(enabled = !working, onClick = {
                        val rules = active.rules.filterIndexed { index, _ -> index != removal }
                        persist(RuleSettings(rules, active.enabled && rules.isNotEmpty())) { deleting = null }
                    }) { Text(stringResource(R.string.delete_rule)) }
                },
                dismissButton = {
                    TextButton(enabled = !working, onClick = { deleting = null; feedback = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
    }
}

private val Audience.label: Int
    get() = when (this) {
        Audience.DIRECT -> R.string.audience_direct
        Audience.NUMBER -> R.string.audience_number
        Audience.GROUP -> R.string.audience_group
    }

@Composable
private fun RuleEditor(
    existing: SavedRule?,
    working: Boolean,
    saveFeedback: Int?,
    onCancel: () -> Unit,
    onSave: (SavedRule) -> Unit,
) {
    var audienceName by rememberSaveable { mutableStateOf((existing?.audience ?: Audience.DIRECT).name) }
    val audience = Audience.valueOf(audienceName)
    var target by rememberSaveable { mutableStateOf(existing?.target.orEmpty()) }
    var pattern by rememberSaveable { mutableStateOf(existing?.pattern.orEmpty()) }
    var reply by rememberSaveable { mutableStateOf(existing?.reply.orEmpty()) }
    var sample by rememberSaveable { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Int?>(null) }
    var testFeedback by remember { mutableStateOf<Int?>(null) }
    val canEdit = !working

    Column(
        Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(if (existing == null) R.string.new_rule else R.string.edit_rule),
            style = MaterialTheme.typography.headlineMedium)
        Column {
            for (option in Audience.entries) {
                FilterChip(selected = audience == option, enabled = canEdit, onClick = {
                    if (audience != option) {
                        audienceName = option.name
                        target = ""
                        feedback = null
                    }
                }, label = { Text(stringResource(option.label)) })
            }
        }
        if (audience != Audience.DIRECT) {
            val isNumber = audience == Audience.NUMBER
            OutlinedTextField(
                value = target,
                onValueChange = { if (it.length <= ReplyRule.MAX_TARGET) { target = it; feedback = null } },
                modifier = Modifier.fillMaxWidth(),
                enabled = canEdit,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (isNumber) KeyboardType.Phone else KeyboardType.Text),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = if (isNumber) TextDirection.Ltr else TextDirection.Content,
                ),
                label = { Text(stringResource(if (isNumber) R.string.number_label else R.string.group_label)) },
                supportingText = { Text(stringResource(if (isNumber) R.string.number_hint else R.string.group_hint)) },
            )
        }
        OutlinedTextField(
            value = pattern,
            onValueChange = {
                if (it.length <= ReplyRule.MAX_PATTERN) {
                    pattern = it
                    feedback = null
                    testFeedback = null
                }
            },
            label = { Text(stringResource(R.string.pattern)) },
            supportingText = { Text(stringResource(R.string.pattern_hint)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = canEdit,
            singleLine = true,
        )
        OutlinedTextField(
            value = reply,
            onValueChange = {
                if (it.length <= ReplyRule.MAX_REPLY) {
                    reply = it
                    feedback = null
                }
            },
            label = { Text(stringResource(R.string.reply)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = canEdit,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = canEdit, onClick = {
                val normalized = when (audience) {
                    Audience.NUMBER -> ReplyRule.phoneNumber(target)
                    Audience.GROUP -> target.takeIf { it.isNotBlank() }
                    Audience.DIRECT -> ""
                }
                feedback = when {
                    normalized == null -> if (audience == Audience.NUMBER) R.string.number_invalid else R.string.group_invalid
                    ReplyRule.evaluate(pattern, "") == MatchResult.INVALID -> R.string.invalid
                    !ReplyRule.validReply(reply) -> R.string.reply_required
                    else -> {
                        onSave(SavedRule(pattern, reply, audience, normalized))
                        null
                    }
                }
            }) { Text(stringResource(R.string.save)) }
            TextButton(enabled = canEdit, onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
        (feedback ?: saveFeedback)?.let { Feedback(it) }

        Text(stringResource(R.string.test_title), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = sample,
            onValueChange = {
                if (it.length <= ReplyRule.MAX_MESSAGE) {
                    sample = it
                    testFeedback = null
                }
            },
            label = { Text(stringResource(R.string.sample)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(enabled = sample.isNotBlank() && canEdit, onClick = {
            testFeedback = when (ReplyRule.evaluate(pattern, sample)) {
                MatchResult.INVALID -> R.string.invalid
                MatchResult.MATCH -> R.string.matched
                MatchResult.NO_MATCH -> R.string.no_match
            }
        }) { Text(stringResource(R.string.test)) }
        testFeedback?.let { Feedback(it) }
    }
}

@Composable
private fun Feedback(message: Int) {
    Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
