// Displays notification access, the automation switch and the editable rule.
package com.wareply.app

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
            val scheme = if (dark) darkColorScheme(primary = Color(0xFF8FD9BC))
                else lightColorScheme(primary = Color(0xFF146B52))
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
    var pattern by rememberSaveable { mutableStateOf("") }
    var reply by rememberSaveable { mutableStateOf("") }
    var sample by rememberSaveable { mutableStateOf("") }
    var restored by rememberSaveable { mutableStateOf(false) }
    var saved by remember { mutableStateOf<RuleSettings?>(null) }
    var feedback by remember { mutableStateOf<Int?>(null) }
    var testFeedback by remember { mutableStateOf<Int?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(store) {
        val settings = withContext(Dispatchers.IO) { store.read() }
        if (!restored) {
            pattern = settings.pattern
            reply = settings.reply
            restored = true
        }
        saved = settings
    }

    fun persist(settings: RuleSettings) {
        working = true
        scope.launch {
            try {
                val success = withContext(Dispatchers.IO) { store.save(settings) }
                if (success) saved = settings
                feedback = if (success) R.string.saved else R.string.save_failed
            } finally {
                working = false
            }
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("WAReply", style = MaterialTheme.typography.headlineLarge)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.access_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(if (accessGranted) R.string.access_granted else R.string.access_needed))
                        OutlinedButton(onClick = openSettings) { Text(stringResource(R.string.settings)) }
                    }
                }

                val active = saved
                val canEdit = active != null && !working
                val automation = stringResource(R.string.automation)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(automation, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = active?.enabled == true,
                        onCheckedChange = { checked ->
                            if (active != null) persist(active.copy(enabled = checked))
                        },
                        enabled = canEdit && (active.enabled || (accessGranted && active.pattern.isNotBlank())),
                        modifier = Modifier.semantics { contentDescription = automation },
                    )
                }

                Text(stringResource(R.string.rule_title), style = MaterialTheme.typography.titleLarge)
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
                Button(
                    enabled = canEdit,
                    onClick = {
                        when {
                            ReplyRule.evaluate(pattern, "") == MatchResult.INVALID -> feedback = R.string.invalid
                            !ReplyRule.validReply(reply) -> feedback = R.string.reply_required
                            active != null -> persist(active.copy(pattern = pattern, reply = reply))
                        }
                    },
                ) { Text(stringResource(R.string.save)) }
                feedback?.let {
                    Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }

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
                testFeedback?.let {
                    Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        }
    }
}
