// Hosts the rule list, the rule editor and its condition pages, Settings and the update dialog.
package com.wareply.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wareply.app.crash.CrashGuard
import com.wareply.app.crash.CrashReportActivity
import com.wareply.app.crash.CrashReportScreen
import com.wareply.app.rules.Rule
import com.wareply.app.service.BackgroundReplies
import com.wareply.app.service.PendingReplies
import com.wareply.app.service.ReplyListener
import com.wareply.app.service.keepRepliesInForeground
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.MainTabs
import com.wareply.app.ui.Notice
import com.wareply.app.ui.Page
import com.wareply.app.ui.TabPager
import com.wareply.app.ui.TabSwipe
import com.wareply.app.ui.draft.DraftResultScreen
import com.wareply.app.ui.draft.DraftScreen
import com.wareply.app.ui.editor.DelayScreen
import com.wareply.app.ui.editor.DiscardDialog
import com.wareply.app.ui.editor.EditorScreen
import com.wareply.app.ui.editor.FollowUpsScreen
import com.wareply.app.ui.editor.MoreOptionsScreen
import com.wareply.app.ui.editor.PauseScreen
import com.wareply.app.ui.editor.TimeLimitScreen
import com.wareply.app.ui.editor.WhenScreen
import com.wareply.app.ui.editor.WhoScreen
import com.wareply.app.ui.help.BatteryGuideScreen
import com.wareply.app.ui.help.CheckupScreen
import com.wareply.app.ui.help.LogScreen
import com.wareply.app.ui.home.HomeScreen
import com.wareply.app.ui.rememberTabPager
import com.wareply.app.ui.settings.AboutScreen
import com.wareply.app.ui.settings.AiSettingsScreen
import com.wareply.app.ui.settings.AutomationControlScreen
import com.wareply.app.ui.settings.AutomationEventsScreen
import com.wareply.app.ui.settings.AutomationScreen
import com.wareply.app.ui.settings.ChatAppsScreen
import com.wareply.app.ui.settings.DefaultsScreen
import com.wareply.app.ui.settings.DialogflowSettingsScreen
import com.wareply.app.ui.settings.LicensesScreen
import com.wareply.app.ui.settings.OptedOutScreen
import com.wareply.app.ui.settings.PhoneStatus
import com.wareply.app.ui.settings.PrivacyScreen
import com.wareply.app.ui.settings.ReplySafeguardsScreen
import com.wareply.app.ui.settings.SettingsScreen
import com.wareply.app.ui.settings.UpdateDialog
import com.wareply.app.ui.shownTab
import com.wareply.app.ui.stats.StatsScreen
import com.wareply.app.ui.theme.AppTheme
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.wizard.RuleWizardScreen
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.update.Updates
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    private var phone by mutableStateOf(PhoneStatus())
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private val askToPostNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        phone = readPhoneStatus()
        if (!allowed && Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            // An explicit tap on the setup row can still open Settings if Android has stopped showing the dialog.
            notificationPromptDismissed = true
        }
    }
    private var notificationPromptDismissed = false

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.withAppLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        migrateAppLanguage()
        themeMode = AppPrefs(this).themeMode
        // Read before the first frame, so a warning for "not allowed" never shows just because the real state is not read yet.
        phone = readPhoneStatus()
        if (savedInstanceState == null && !skipsCrashReport(intent) &&
            CrashGuard.hasReport(this)
        ) {
            startActivity(CrashReportActivity.intent(this))
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            AppTheme(themeMode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App() }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun App() {
        val vm: AppViewModel = viewModel()
        val state by vm.ui.collectAsStateWithLifecycle()
        val editorScroll = key(state.draft?.id) { rememberScrollState() }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
        val snackbar = remember { SnackbarHostState() }
        var confirmDiscard by rememberSaveable { mutableStateOf(false) }

        val saved = stringResource(R.string.saved)
        val created = stringResource(R.string.wizard_created)
        val createdOff = stringResource(R.string.wizard_created_off)
        val savedOff = stringResource(R.string.saved_off)
        val turnOn = stringResource(R.string.turn_on)
        val failed = stringResource(R.string.save_failed)
        val deleted = stringResource(R.string.rule_deleted)
        val undo = stringResource(R.string.undo)
        val backedUp = stringResource(R.string.backup_saved)
        val backupFailed = stringResource(R.string.backup_failed)
        val restored = stringResource(R.string.restore_done)
        val draftAdded = stringResource(R.string.draft_added)
        val invalid = stringResource(R.string.restore_invalid)
        val tooMany = pluralStringResource(R.plurals.restore_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
        val statsSaved = stringResource(R.string.stats_export_saved)
        val statsFailed = stringResource(R.string.stats_export_failed)
        // Collected once, not keyed on the notice: clearing the notice would otherwise restart
        // the effect and cancel the snackbar it just started.
        LaunchedEffect(vm) {
            vm.ui.map { it.notice }.distinctUntilChanged().filterNotNull().collect { notice ->
                vm.noticeShown()
                when (notice) {
                    Notice.SAVED -> snackbar.showSnackbar(saved)

                    Notice.SAVED_OFF ->
                        if (snackbar.showSnackbar(savedOff, turnOn, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            if (phone.access) vm.setEnabled(true) else openAccessSettings()
                        }

                    Notice.SAVE_FAILED -> snackbar.showSnackbar(failed, duration = SnackbarDuration.Long)

                    Notice.DELETED ->
                        if (snackbar.showSnackbar(deleted, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            vm.undoDelete()
                        }

                    Notice.BACKED_UP -> snackbar.showSnackbar(backedUp)

                    Notice.BACKUP_FAILED -> snackbar.showSnackbar(backupFailed, duration = SnackbarDuration.Long)

                    Notice.RESTORED ->
                        if (snackbar.showSnackbar(restored, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            vm.undoRestore()
                        }

                    Notice.RESTORE_INVALID -> snackbar.showSnackbar(invalid, duration = SnackbarDuration.Long)

                    Notice.RESTORE_TOO_MANY -> snackbar.showSnackbar(tooMany, duration = SnackbarDuration.Long)

                    Notice.STATS_SAVED -> snackbar.showSnackbar(statsSaved)

                    Notice.STATS_FAILED -> snackbar.showSnackbar(statsFailed, duration = SnackbarDuration.Long)

                    Notice.CREATED ->
                        if (snackbar.showSnackbar(created, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            vm.undoCreate()
                        }

                    Notice.CREATED_OFF ->
                        if (snackbar.showSnackbar(createdOff, turnOn, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            if (phone.access) vm.setEnabled(true) else openAccessSettings()
                        }

                    Notice.DRAFT_ADDED ->
                        if (snackbar.showSnackbar(draftAdded, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            vm.undoRestore()
                        }
                }
            }
        }

        fun leave() {
            if (state.page == Page.EDITOR && state.dirty) confirmDiscard = true else vm.back()
        }
        BackHandler(enabled = state.page != Page.HOME) { leave() }

        val tabs = state.page in setOf(Page.HOME, Page.STATS, Page.SETTINGS)
        val motion = MaterialTheme.motionScheme
        val entryOffset = with(LocalDensity.current) { Space.s.roundToPx() }
        val pager = rememberTabPager(state.page)
        // Keep the outgoing page's data during its exit. The content key keeps draft edits from animating as navigation.
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).then(if (tabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
                AnimatedContent(
                    targetState = state,
                    // The three tabs share one key: the pager moves between them, so only other pages animate as navigation.
                    contentKey = { (if (TabSwipe.isTab(it.page)) Page.HOME else it.page) to it.draft?.id },
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { entryOffset }) togetherWith
                            fadeOut(motion.fastEffectsSpec())
                    },
                    label = "page",
                ) { pageState ->
                    val page = pageState.page
                    val draft = pageState.draft
                    when {
                        TabSwipe.isTab(page) && draft == null -> TabPager(pager, page, vm::openTab) { tab ->
                            when (tab) {
                                Page.STATS -> StatsScreen(pageState, vm, snackbar)

                                Page.SETTINGS -> SettingsScreen(
                                    phone, vm, ::openAccessSettings, ::allowBackgroundNotification, themeMode, ::changeTheme, ::changeLanguage,
                                )

                                else -> HomeScreen(pageState, phone, snackbar, vm, ::openAccessSettings, ::allowBackgroundNotification)
                            }
                        }

                        page == Page.AI -> AiSettingsScreen(vm)

                        page == Page.DIALOGFLOW -> DialogflowSettingsScreen(vm)

                        page == Page.WIZARD -> RuleWizardScreen(vm, pageState.wizardGoal)

                        page == Page.DRAFT -> DraftScreen(pageState, vm)

                        page == Page.DRAFT_RESULT -> DraftResultScreen(pageState, vm)

                        page == Page.AUTOMATION -> AutomationScreen(vm)

                        page == Page.AUTOMATION_CONTROL -> AutomationControlScreen(vm)

                        page == Page.AUTOMATION_EVENTS -> AutomationEventsScreen(vm)

                        page == Page.RULE_DEFAULTS -> DefaultsScreen(vm)

                        page == Page.REPLY_SAFEGUARDS -> ReplySafeguardsScreen(vm)

                        page == Page.OPTED_OUT -> OptedOutScreen(vm)

                        page == Page.CHAT_APPS -> ChatAppsScreen(vm)

                        page == Page.ABOUT -> AboutScreen(vm)

                        page == Page.CRASH_REPORT -> CrashReportScreen(vm::back)

                        page == Page.BATTERY -> BatteryGuideScreen(phone, vm)

                        page == Page.LOG -> LogScreen(vm)

                        page == Page.CHECK -> CheckupScreen(pageState, phone, vm, ::openAccessSettings)

                        page == Page.PRIVACY -> PrivacyScreen(vm::back)

                        page == Page.LICENSES -> LicensesScreen(vm::back)

                        page == Page.HOME || draft == null -> HomeScreen(pageState, phone, snackbar, vm, ::openAccessSettings, ::allowBackgroundNotification)

                        page == Page.EDITOR -> {
                            val pageScroll = remember(draft.id) { editorScroll }
                            EditorScreen(pageState, snackbar, vm, pageScroll, ::leave)
                        }

                        page == Page.WHO -> WhoScreen(draft, pageState.problems, vm::change, vm::back)

                        page == Page.WHEN -> WhenScreen(draft, vm::change, vm::back)

                        page == Page.DELAY -> DelayScreen(draft, vm::change, vm::back)

                        page == Page.PAUSE -> PauseScreen(draft, vm::change, vm::back)

                        page == Page.FOLLOW_UPS -> FollowUpsScreen(pageState, snackbar, vm)

                        page == Page.MORE -> MoreOptionsScreen(draft, vm::change, vm::back)

                        else -> TimeLimitScreen(draft, vm::change, vm::back)
                    }
                }
            }
            if (tabs) MainTabs(pager.shownTab(), vm::openTab)
        }
        UpdateDialog()
        // Each time WAReply comes to the front, not only when it starts; the schedule limits it to once an hour.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            val prefs = UpdatePrefs(applicationContext)
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { Updates.onForeground(this@MainActivity, prefs, lifecycle) }
        }
        LaunchedEffect(lifecycle, vm) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                combine(vm.ui, snapshotFlow { phone }) { ui, current ->
                    ui.loaded && !ui.saving && keepRepliesInForeground(ui.settings.enabled, current.access, current.backgroundAlertAvailable)
                }.distinctUntilChanged().collect { start ->
                    if (start) BackgroundReplies.startFromActivity(this@MainActivity)
                }
            }
        }
        if (confirmDiscard) {
            DiscardDialog(onKeep = { confirmDiscard = false }) {
                confirmDiscard = false
                vm.back()
            }
        }
    }

    private fun changeTheme(mode: ThemeMode) {
        AppPrefs(this).themeMode = mode
        themeMode = mode
    }

    private fun changeLanguage(language: AppLanguage) {
        if (AppLanguage.current(this) == language) return
        language.apply(this)
        if (Build.VERSION.SDK_INT < 33) recreate()
    }

    private fun openAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun allowBackgroundNotification() {
        if (Build.VERSION.SDK_INT >= 33 && !notificationPromptDismissed &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askToPostNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            BackgroundReplies.openAlertSettings(this)
        }
    }

    private fun readPhoneStatus() = PhoneStatus(
        access = ReplyListener.accessGranted(this),
        unrestrictedBattery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
        replyAlertsAvailable = PendingReplies.alertsAvailable(this),
        backgroundAlertAvailable = BackgroundReplies.alertsAvailable(this),
    )

    override fun onResume() {
        super.onResume()
        phone = readPhoneStatus()
        ReplyListener.requestConnection(applicationContext)
    }

    companion object {
        internal const val SKIP_CRASH_REPORT = "com.wareply.app.SKIP_CRASH_REPORT"

        /**
         * This activity is exported, so any app can start it with extras Android cannot unpack
         * (an unknown Parcelable throws on first read). Those must not stop the app from opening.
         */
        internal fun skipsCrashReport(intent: Intent?): Boolean = try {
            intent?.getBooleanExtra(SKIP_CRASH_REPORT, false) == true
        } catch (_: RuntimeException) {
            false
        }
    }
}
