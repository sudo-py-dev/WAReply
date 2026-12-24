// The rule list, and what shows in its place before the first rule.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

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
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.ToastHost
import com.wareply.app.ui.settings.PhoneStatus
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.brandGreen
import com.wareply.app.ui.wizard.StarterChoices
import com.wareply.app.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
        snackbarHost = { ToastHost(snackbar) },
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
