// The rule list: the automation switch, notification access, and each rule at a glance.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSearch
import com.wareply.app.rules.RuleTemplate
import com.wareply.app.rules.RuleTemplates
import com.wareply.app.rules.SetupStep
import com.wareply.app.rules.SetupSteps
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.accent
import com.wareply.app.ui.theme.brandGreen
import com.wareply.app.update.Updates
import java.time.LocalDate
import java.util.UUID

@Composable
fun HomeScreen(
    state: UiState,
    accessGranted: Boolean,
    snackbar: SnackbarHostState,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
) {
    val rules = state.settings.rules
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(RuleSearch.Filter.ALL) }
    val focusManager = LocalFocusManager.current
    val motion = MaterialTheme.motionScheme
    val searching = query.isNotBlank() || filter != RuleSearch.Filter.ALL
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val showFab = state.loaded && rules.isNotEmpty() && rules.size < Rule.MAX_RULES
    var fabHeight by remember { mutableIntStateOf(0) }
    val fabClearance = if (showFab) with(LocalDensity.current) { fabHeight.toDp() } else 0.dp
    val setupDone = SetupSteps.pending(accessGranted, rules.size, state.settings.enabled).isEmpty()
    // The checklist stays until every step is done once, so the last two steps can show as done too.
    val showSetup = state.loaded && !state.setupFinished && !setupDone
    LaunchedEffect(state.loaded, setupDone) { if (state.loaded && setupDone) vm.finishSetup() }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { AppTitle() },
                scrollBehavior = scroll,
                actions = { HomeMenu(state, vm) },
            )
        },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = vm::newRule,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.onSizeChanged { fabHeight = it.height },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_rule)) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Space.l, end = Space.l, top = Space.s,
                    bottom = fabClearance + Space.xl,
                ),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                if (Updates.canInstall && Updates.release != null) item { UpdateBanner() }
                // The checklist asks for access itself, so the banner would say it twice.
                if (!accessGranted && !showSetup) item { AccessBanner(openAccessSettings) }
                if (showSetup) {
                    item {
                        SetupCard(accessGranted, rules.size, state.settings.enabled) { step ->
                            when (step) {
                                SetupStep.ACCESS -> openAccessSettings()
                                SetupStep.RULE -> vm.newRule()
                                SetupStep.TURN_ON -> if (accessGranted) vm.setEnabled(true) else openAccessSettings()
                            }
                        }
                    }
                }
                if (state.loaded && rules.isNotEmpty()) {
                    item {
                        TonalPanel {
                            SwitchRow(
                                icon = Icons.Outlined.Autorenew,
                                title = stringResource(R.string.automation),
                                supporting = when {
                                    !accessGranted && state.settings.enabled -> stringResource(R.string.access_title)
                                    state.settings.enabled -> stringResource(R.string.status_on)
                                    else -> stringResource(R.string.status_off)
                                },
                                checked = state.settings.enabled,
                                onChange = { if (it && !accessGranted) openAccessSettings() else vm.setEnabled(it) },
                            )
                        }
                    }
                    item {
                        SearchBar(query, filter, onQuery = { query = it }, onFilter = { filter = it })
                    }
                }
                // The checklist already offers "Add your first rule", so the empty panel is only for later.
                if (state.loaded && rules.isEmpty() && !showSetup) item { EmptyRules(vm::newRule) }
                if (state.loaded && rules.isEmpty()) item { TemplateList(vm) }
                val topLevel = if (searching) RuleSearch.visible(rules, query, filter) else state.topLevel
                if (searching && topLevel.isEmpty() && rules.isNotEmpty()) {
                    item {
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
                            TextButton(onClick = {
                                focusManager.clearFocus()
                                query = ""
                                filter = RuleSearch.Filter.ALL
                            }) { Text(stringResource(R.string.show_all_rules)) }
                        }
                    }
                }
                itemsIndexed(topLevel, key = { _, rule -> rule.id }) { index, rule ->
                    // Moving a rule inside a filtered list would be confusing, so ordering is hidden while searching.
                    RuleCard(
                        rule, if (searching) 0 else index, if (searching) 1 else topLevel.size,
                        state.followUps(rule.id).size,
                        canDuplicate = rules.size < Rule.MAX_RULES, vm = vm, query = query,
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.fastEffectsSpec(),
                            placementSpec = motion.fastSpatialSpec(),
                            fadeOutSpec = motion.fastEffectsSpec(),
                        ),
                    )
                }
                if (rules.size >= Rule.MAX_RULES) item { Text(stringResource(R.string.rule_limit, Rule.MAX_RULES)) }
            }
        }
    }
}

/** A search field and an on/off filter for the rule list. */
@Composable
private fun SearchBar(
    query: String,
    filter: RuleSearch.Filter,
    onQuery: (String) -> Unit,
    onFilter: (RuleSearch.Filter) -> Unit,
) {
    var filterOpen by remember { mutableStateOf(false) }
    val filterLabel = stringResource(filter.label())
    val active = filter != RuleSearch.Filter.ALL
    OutlinedTextField(
        value = query,
        onValueChange = { onQuery(it.take(Rule.MAX_TRIGGER)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.search_rules)) },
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
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = MaterialTheme.shapes.extraLarge,
    )
}

private fun RuleSearch.Filter.label(): Int = when (this) {
    RuleSearch.Filter.ALL -> R.string.filter_all
    RuleSearch.Filter.ON -> R.string.filter_on
    RuleSearch.Filter.OFF -> R.string.filter_off
}

/** Statistics, back up and restore, behind the top bar's overflow button. */
@Composable
private fun HomeMenu(state: UiState, vm: AppViewModel) {
    var open by remember { mutableStateOf(false) }
    // The system picker chooses where the file goes, so an existing file is never overwritten silently.
    val backUp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
        uri?.let(vm::backUp)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::readBackup)
    }
    Box {
        IconButton(onClick = { open = true }, enabled = state.loaded) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(
            shape = MaterialTheme.shapes.small,
            expanded = open, onDismissRequest = { open = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.statistics)) },
                leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                onClick = { open = false; vm.openStats() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.back_up_rules)) },
                leadingIcon = { Icon(Icons.Outlined.Upload, contentDescription = null) },
                enabled = state.settings.rules.isNotEmpty() && !state.saving,
                onClick = { open = false; backUp.launch("wareply-rules-${LocalDate.now()}.json") },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.restore_rules)) },
                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                enabled = !state.saving,
                // Some file managers label JSON as plain text or a generic file.
                onClick = { open = false; restore.launch(arrayOf(BACKUP_TYPE, "text/plain", "application/octet-stream")) },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings)) },
                leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                onClick = { open = false; vm.openScreen(Page.SETTINGS) },
            )
        }
    }
    state.pendingRestore?.let { RestoreDialog(it.size, state.settings.rules.size, vm) }
}

/** Asks whether a backup replaces the current rules or is added after them. */
@Composable
private fun RestoreDialog(count: Int, current: Int, vm: AppViewModel) {
    val canAdd = current + count <= Rule.MAX_RULES
    AlertDialog(
        onDismissRequest = vm::cancelRestore,
        icon = { Icon(Icons.Outlined.Download, contentDescription = null) },
        title = { Text(pluralStringResource(R.plurals.restore_title, count, count)) },
        text = {
            Text(
                when {
                    current == 0 -> stringResource(R.string.restore_into_empty)
                    canAdd -> pluralStringResource(R.plurals.restore_choice, current, current)
                    else -> pluralStringResource(R.plurals.restore_replace_only, current, current, Rule.MAX_RULES)
                },
            )
        },
        confirmButton = {
            Row {
                if (current > 0 && canAdd) {
                    TextButton(onClick = { vm.restore(replace = false) }) { Text(stringResource(R.string.restore_add)) }
                }
                TextButton(onClick = { vm.restore(replace = true) }) {
                    Text(stringResource(if (current == 0) R.string.restore else R.string.restore_replace))
                }
            }
        },
        dismissButton = { TextButton(onClick = vm::cancelRestore) { Text(stringResource(R.string.cancel)) } },
    )
}

private const val BACKUP_TYPE = "application/json"

/** The app icon and the name, with "WA" in the brand green. The icon is decorative; the name is read once. */
@Composable
private fun AppTitle() {
    val name = stringResource(R.string.app_name)
    val green = MaterialTheme.colorScheme.brandGreen
    val title = remember(name, green) {
        buildAnnotatedString {
            if (name.startsWith(BRAND_PREFIX)) {
                withStyle(SpanStyle(color = green, fontWeight = FontWeight.Bold)) { append(BRAND_PREFIX) }
                append(name.removePrefix(BRAND_PREFIX))
            } else {
                append(name)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s + Space.xxs)) {
        Image(painterResource(R.drawable.ic_wareply), contentDescription = null, modifier = Modifier.size(UiSize.titleLogo))
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

private const val BRAND_PREFIX = "WA"

/**
 * Stays at the top of the rule list while a newer version is waiting, so closing the update dialog
 * doesn't hide it. The button reopens that dialog, which downloads, checks and installs.
 */
@Composable
private fun UpdateBanner() {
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
private fun AccessBanner(openAccessSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.tertiaryContainer) {
        Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.NotificationsOff, contentDescription = null)
                Text(stringResource(R.string.access_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(R.string.access_needed), style = MaterialTheme.typography.bodyMedium)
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

/**
 * What the app does, in one line, and the first-run steps. Each step that is not done yet can be
 * tapped to do it; turning on waits for the first rule.
 */
@Composable
private fun SetupCard(accessGranted: Boolean, ruleCount: Int, enabled: Boolean, onStep: (SetupStep) -> Unit) {
    val steps = listOf(
        SetupStep.ACCESS to R.string.setup_access,
        SetupStep.RULE to R.string.setup_rule,
        SetupStep.TURN_ON to R.string.setup_on,
    )
    val colors = MaterialTheme.colorScheme
    val doneLabel = stringResource(R.string.setup_step_done)
    val todoLabel = stringResource(R.string.setup_step_todo)
    CardSurface {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
            Column(Modifier.padding(horizontal = Space.l, vertical = Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Text(stringResource(R.string.setup_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.setup_intro), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            steps.forEach { (step, label) ->
                val done = SetupSteps.isDone(step, accessGranted, ruleCount, enabled)
                val active = SetupSteps.canStart(step, accessGranted, ruleCount, enabled)
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (active) Modifier.clickable(role = Role.Button) { onStep(step) } else Modifier)
                        .heightIn(min = UiSize.touchTarget)
                        .padding(horizontal = Space.l, vertical = Space.s)
                        .semantics(mergeDescendants = true) { stateDescription = if (done) doneLabel else todoLabel },
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (done) colors.primary else colors.outline,
                    )
                    Text(
                        stringResource(label),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) colors.onSurface else colors.onSurfaceVariant,
                    )
                    if (active) Chevron()
                }
            }
        }
    }
}

/** One-tap starting points for a first rule. Each opens the editor with the rule filled in. */
@Composable
private fun TemplateList(vm: AppViewModel) {
    val resources = LocalResources.current
    fun open(template: RuleTemplate, name: Int, reply: Int, keywords: Int? = null) = vm.newRule(
        RuleTemplates.build(
            template, UUID.randomUUID().toString(), resources.getString(name), resources.getString(reply),
            keywords?.let(resources::getString).orEmpty(),
        ),
    )
    CardSurface {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
            Text(
                stringResource(R.string.tpl_title),
                Modifier.padding(horizontal = Space.l, vertical = Space.s).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            SettingRow(
                Icons.Outlined.NotificationsOff, stringResource(R.string.tpl_away_name), stringResource(R.string.tpl_away_desc),
                onClick = { open(RuleTemplate.AWAY, R.string.tpl_away_name, R.string.tpl_away_reply) },
            )
            SettingRow(
                Icons.Outlined.AccessTime, stringResource(R.string.tpl_closed_name), stringResource(R.string.tpl_closed_desc),
                onClick = { open(RuleTemplate.CLOSED, R.string.tpl_closed_name, R.string.tpl_closed_reply) },
            )
            SettingRow(
                Icons.Outlined.ChatBubbleOutline, stringResource(R.string.tpl_welcome_name), stringResource(R.string.tpl_welcome_desc),
                onClick = { open(RuleTemplate.WELCOME, R.string.tpl_welcome_name, R.string.tpl_welcome_reply) },
            )
            SettingRow(
                Icons.Outlined.Info, stringResource(R.string.tpl_question_name), stringResource(R.string.tpl_question_desc),
                onClick = { open(RuleTemplate.QUESTION, R.string.tpl_question_name, R.string.tpl_question_reply, R.string.tpl_question_keywords) },
            )
        }
    }
}

@Composable
private fun EmptyRules(onNewRule: () -> Unit) {
    TonalPanel {
        Column(
            Modifier.fillMaxWidth().padding(Space.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Image(painterResource(R.drawable.ic_wareply), contentDescription = null, modifier = Modifier.size(UiSize.emptyStateIcon))
            Text(stringResource(R.string.rules_empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.rules_empty), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AddButton(stringResource(R.string.new_rule), onNewRule, prominent = true)
        }
    }
}

/** A rule at a glance, with its own switch and a menu to reorder, copy or delete it. */
@Composable
fun RuleCard(
    rule: Rule,
    index: Int,
    count: Int,
    followUps: Int,
    canDuplicate: Boolean,
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    query: String = "",
) {
    var menu by remember { mutableStateOf(false) }
    val title = ruleTitle(rule)
    val on = stringResource(R.string.rule_on)
    val off = stringResource(R.string.rule_off)
    val firstReply = if (rule.silent) stringResource(R.string.silent_summary) else rule.replies.firstOrNull { it.isNotBlank() }.orEmpty()
    val hint = when {
        query.isBlank() -> null

        !RuleSearch.matches(rule, query) -> R.string.match_in_follow_up

        RuleSearch.highlights(title, query).isEmpty() && RuleSearch.highlights(firstReply, query).isEmpty() ->
            R.string.match_elsewhere

        else -> null
    }
    val (triggerIcon, triggerAccent) = when {
        rule.silent -> Icons.Outlined.Block to Accent.HIGHLIGHT
        rule.kind == TriggerKind.FIRST_MESSAGE -> Icons.Outlined.ChatBubbleOutline to Accent.HIGHLIGHT
        rule.kind == TriggerKind.TEXT -> Icons.Outlined.TextFields to Accent.ORGANIZE
        else -> Icons.Outlined.FlashOn to Accent.ACTION
    }
    val triggerColor = MaterialTheme.colorScheme.accent(triggerAccent).ink
    // Surface's own onClick clips the ripple to the card's rounded corners.
    Surface(
        onClick = { vm.edit(rule.id) },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = Space.l, top = Space.m, bottom = Space.m), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Icon(triggerIcon, contentDescription = null, tint = triggerColor, modifier = Modifier.size(UiSize.iconXs))
                    Text(
                        triggerSummary(rule),
                        style = MaterialTheme.typography.labelLarge,
                        color = triggerColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(highlighted(title, query), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    highlighted(firstReply, query), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                hint?.let {
                    Text(
                        stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (RuleEngine.snoozed(rule, System.currentTimeMillis())) {
                    Text(
                        stringResource(
                            R.string.paused_until,
                            android.text.format.DateUtils.formatDateTime(
                                LocalContext.current, rule.snoozedUntil,
                                android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_SHOW_TIME or
                                    android.text.format.DateUtils.FORMAT_ABBREV_ALL,
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                conditionsSummary(rule)?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (followUps > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Icon(
                            Icons.Outlined.AccountTree, contentDescription = null, modifier = Modifier.size(UiSize.iconXs),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            pluralStringResource(R.plurals.follow_up_count, followUps, followUps),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = { vm.setRuleEnabled(rule.id, it) },
                modifier = Modifier.padding(start = Space.s).semantics {
                    contentDescription = title
                    stateDescription = if (rule.enabled) on else off
                },
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.rule_actions, title))
                }
                DropdownMenu(
                    shape = MaterialTheme.shapes.small,
                    expanded = menu, onDismissRequest = { menu = false },
                ) {
                    if (index > 0) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.move_up)) },
                            leadingIcon = { Icon(Icons.Outlined.ArrowUpward, contentDescription = null) },
                            onClick = { menu = false; vm.move(rule.id, -1) },
                        )
                    }
                    if (index < count - 1) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.move_down)) },
                            leadingIcon = { Icon(Icons.Outlined.ArrowDownward, contentDescription = null) },
                            onClick = { menu = false; vm.move(rule.id, 1) },
                        )
                    }
                    if (canDuplicate && !rule.isFollowUp) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.duplicate)) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = { menu = false; vm.duplicate(rule.id) },
                        )
                    }
                    if (RuleEngine.snoozed(rule, System.currentTimeMillis())) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.resume_rule)) },
                            leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                            onClick = { menu = false; vm.snooze(rule.id, 0) },
                        )
                    } else {
                        listOf(R.string.pause_hour to 60L, R.string.pause_day to 24 * 60L, R.string.pause_week to 7 * 24 * 60L).forEach { (label, minutes) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(label)) },
                                leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                                onClick = { menu = false; vm.snooze(rule.id, minutes * 60_000L) },
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_rule)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = { menu = false; vm.delete(rule.id) },
                    )
                }
            }
        }
    }
}
