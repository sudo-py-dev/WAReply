// The rule list: the automation switch, notification access, and each rule at a glance.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleSearch
import com.wareply.app.rules.WizardGoal
import com.wareply.app.service.ReplyListener
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.brandGreen
import com.wareply.app.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * What the app is doing, what it did last, and the master switch. A stalled connection offers a
 * reconnect, while a missing grant opens Android settings.
 */
@Composable
private fun StatusCard(state: UiState, accessGranted: Boolean, vm: AppViewModel, openAccessSettings: () -> Unit) {
    val context = LocalContext.current
    val connected by ReplyListener.connection.collectAsStateWithLifecycle()
    var last by remember { mutableStateOf<LogEntry?>(null) }
    LaunchedEffect(connected, state.statsCache, state.settings.enabled) {
        last = withContext(Dispatchers.IO) { ReplyLogStore(context.applicationContext).read().firstOrNull() }
    }
    val on = state.settings.enabled
    var waitingForListener by remember(connected, on, accessGranted) { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, connected, on, accessGranted) {
        if (!connected && on && accessGranted) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                waitingForListener = true
                delay(LISTENER_GRACE_MILLIS)
                waitingForListener = false
            }
        }
    }
    val status = homeStatus(accessGranted, connected, on, anyRuleOn(state.settings.rules), waitingForListener)
    val colors = MaterialTheme.colorScheme
    val name = stringResource(R.string.automation)
    val title = stringResource(
        when (status) {
            HomeStatus.OK -> R.string.home_status_ok
            HomeStatus.NO_ACCESS -> R.string.home_status_lost
            HomeStatus.CONNECTING -> R.string.home_status_connecting
            HomeStatus.DISCONNECTED -> R.string.home_status_disconnected
            HomeStatus.OFF -> R.string.home_status_off
            HomeStatus.NO_RULE_ON -> R.string.home_status_no_rule_on
        },
    )
    val detail = last?.let {
        stringResource(
            R.string.home_status_last,
            stringResource(it.outcome.label()),
            DateUtils.getRelativeTimeSpanString(it.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
        )
    } ?: stringResource(R.string.home_status_none)
    val reconnect = { ReplyListener.reconnect(context) }
    val fix: (() -> Unit)? = when (status) {
        HomeStatus.NO_ACCESS -> openAccessSettings
        HomeStatus.DISCONNECTED -> reconnect
        else -> null
    }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = if (status.isError) colors.errorContainer else colors.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(start = Space.m, top = Space.s, bottom = Space.s, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when {
                    status.isError -> Icons.Outlined.NotificationsOff
                    status == HomeStatus.OK -> Icons.Outlined.CheckCircle
                    else -> Icons.Outlined.PauseCircle
                },
                contentDescription = null,
                tint = when {
                    status.isError -> colors.onErrorContainer
                    status == HomeStatus.OK -> colors.primary
                    else -> colors.onSurfaceVariant
                },
            )
            Column(
                Modifier.weight(1f).padding(horizontal = Space.m).heightIn(min = UiSize.touchTarget)
                    .let { if (fix != null) it.clickable(role = Role.Button, onClick = fix) else it },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = if (status.isError) colors.onErrorContainer else colors.onSurface)
                Text(
                    detail, style = MaterialTheme.typography.bodySmall,
                    color = if (status.isError) colors.onErrorContainer else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.clip(MaterialTheme.shapes.extraLarge)
                    .toggleable(value = on, role = Role.Switch) { if (it && !accessGranted) openAccessSettings() else vm.setEnabled(it) }
                    .semantics { contentDescription = name }
                    .heightIn(min = UiSize.touchTarget).padding(horizontal = Space.s),
                contentAlignment = Alignment.Center,
            ) { ChatSwitch(on) }
        }
    }
}

@Composable
private fun NoRulesMatch(onShowAll: () -> Unit) {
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

/** A large green rounded square with a dark plus, the one way to start a rule. */
@Composable
private fun NewRuleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.size(60.dp),
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_rule), modifier = Modifier.size(UiSize.iconL))
    }
}

/** The smaller, quieter button above [NewRuleButton]: describe a rule in words and the AI drafts it. */
@Composable
private fun DraftRuleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.size(UiSize.touchTarget),
    ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = stringResource(R.string.draft_button), modifier = Modifier.size(UiSize.iconM))
    }
}

@Composable
fun HomeScreen(
    state: UiState,
    phone: PhoneStatus,
    snackbar: SnackbarHostState,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
    allowBackgroundNotification: () -> Unit,
) {
    val accessGranted = phone.access
    val rules = state.settings.rules
    val prefs = AppPrefs(LocalContext.current)
    LaunchedEffect(Unit) { DoodleSetting.on = prefs.doodle }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(RuleSearch.Filter.ALL) }
    val focusManager = LocalFocusManager.current
    val motion = MaterialTheme.motionScheme
    val searching = query.isNotBlank() || filter != RuleSearch.Filter.ALL
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val showFab = state.loaded && rules.isNotEmpty() && rules.size < Rule.MAX_RULES
    var fabHeight by remember { mutableIntStateOf(0) }
    val fabClearance = if (showFab) with(LocalDensity.current) { fabHeight.toDp() } else 0.dp
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { AppTitle() },
                scrollBehavior = scroll,
                actions = {
                    IconButton(onClick = { vm.openScreen(Page.LOG) }, enabled = state.loaded) {
                        Icon(Icons.Outlined.History, contentDescription = stringResource(R.string.log_title))
                    }
                    HomeMenu(state, vm)
                },
            )
        },
        floatingActionButton = {
            // The wizard's first question lists every kind of rule and links to a blank one, so new rules start there.
            // Above it a smaller button opens the describe-a-rule page, which drafts rules with the user's AI.
            AnimatedVisibility(showFab, enter = fadeIn(motion.fastEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.m),
                    modifier = Modifier.onSizeChanged { fabHeight = it.height },
                ) {
                    DraftRuleButton(onClick = vm::openDraft)
                    NewRuleButton(onClick = { vm.openWizard() })
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // Rows run edge to edge; everything else keeps the page margin.
        val inset = Modifier.padding(horizontal = Space.l)
        DoodleBackground(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter, enabled = DoodleSetting.on) {
            LazyColumn(
                modifier = Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxSize(),
                contentPadding = PaddingValues(
                    top = Space.s,
                    bottom = fabClearance + Space.xl,
                ),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                if (Updates.canInstall && Updates.release != null) item(key = "update") { Box(inset.settle(this, motion)) { UpdateBanner() } }
                // Without rules there is no status card yet, so this banner is the one place that asks for access.
                if (state.loaded && !accessGranted && rules.isEmpty()) {
                    item(key = "access") { Box(inset.settle(this, motion)) { AccessBanner(openAccessSettings) } }
                }
                if (state.loaded && rules.isNotEmpty()) {
                    item(key = "status") { Box(inset.settle(this, motion)) { StatusCard(state, accessGranted, vm, openAccessSettings) } }
                }
                if (state.loaded && state.settings.enabled && accessGranted && !phone.backgroundAlertAvailable) {
                    item(key = "background") {
                        Box(inset.settle(this, motion)) { BackgroundNotificationBanner(allowBackgroundNotification) }
                    }
                }
                // Search and the filter only earn their room once the list is long.
                if ((state.loaded && showSearch(rules.size)) || searching) {
                    item(key = "search") {
                        Box(inset.settle(this, motion)) { SearchBar(query, filter, onQuery = { query = it }, onFilter = { filter = it }) }
                    }
                }
                if (state.loaded && rules.isEmpty()) {
                    item(key = "first") {
                        Box(inset.settle(this, motion)) { FirstRule(onGoal = vm::openWizard, onBlank = vm::newRule, onDescribe = vm::openDraft) }
                    }
                }
                val topLevel = if (searching) RuleSearch.visible(rules, query, filter) else state.topLevel
                if (searching && topLevel.isEmpty() && rules.isNotEmpty()) {
                    item(key = "nomatch") {
                        Box(inset.settle(this, motion)) {
                            NoRulesMatch {
                                focusManager.clearFocus()
                                query = ""
                                filter = RuleSearch.Filter.ALL
                            }
                        }
                    }
                }
                itemsIndexed(topLevel, key = { _, rule -> rule.id }) { index, rule ->
                    // Moving a rule inside a filtered list would be confusing, so ordering is hidden while searching.
                    RuleCard(
                        rule, if (searching) 0 else index, if (searching) 1 else topLevel.size,
                        canDuplicate = rules.size < Rule.MAX_RULES, vm = vm, query = query,
                        modifier = Modifier.settle(this, motion),
                    )
                }
                if (rules.size >= Rule.MAX_RULES) item { Text(stringResource(R.string.rule_limit, Rule.MAX_RULES), inset) }
            }
        }
    }
}

/** How list items settle in, out and into a new place: the same fast motion for the rules and for the cards around them. */
private fun Modifier.settle(scope: LazyItemScope, motion: MotionScheme): Modifier = with(scope) {
    animateItem(
        fadeInSpec = motion.fastEffectsSpec(),
        placementSpec = motion.fastSpatialSpec(),
        fadeOutSpec = motion.fastEffectsSpec(),
    )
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
    ChatDialog(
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
private fun BackgroundNotificationBanner(allowBackgroundNotification: () -> Unit) {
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

/**
 * The empty rule list: one heading with the kinds of rule to start from. Each choice opens the
 * wizard at its next question. Quiet links under it describe a rule for the AI or open the full editor on a blank rule.
 */
@Composable
private fun FirstRule(onGoal: (WizardGoal) -> Unit, onBlank: () -> Unit, onDescribe: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        CardSurface {
            Column(Modifier.fillMaxWidth().padding(top = Space.s)) {
                Text(
                    stringResource(R.string.setup_rule),
                    Modifier.padding(horizontal = Space.l, vertical = Space.s).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                StarterChoices(onGoal, onBlank, onDescribe)
            }
        }
    }
}
