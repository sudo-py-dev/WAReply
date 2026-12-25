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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wareply.app.crash.CrashGuard
import com.wareply.app.crash.CrashReportActivity
import com.wareply.app.service.BackgroundReplies
import com.wareply.app.service.ListenerConnection
import com.wareply.app.service.PendingReplies
import com.wareply.app.service.keepRepliesInForeground
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.MainTabs
import com.wareply.app.ui.NoticeMessages
import com.wareply.app.ui.Page
import com.wareply.app.ui.PageContent
import com.wareply.app.ui.PhoneActions
import com.wareply.app.ui.TabSwipe
import com.wareply.app.ui.editor.DiscardDialog
import com.wareply.app.ui.rememberTabPager
import com.wareply.app.ui.settings.PhoneStatus
import com.wareply.app.ui.settings.UpdateDialog
import com.wareply.app.ui.shownTab
import com.wareply.app.ui.theme.AppTheme
import com.wareply.app.ui.theme.Space
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.update.Updates
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

class MainActivity :
    ComponentActivity(),
    PhoneActions {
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

    @Composable
    private fun App() {
        val vm: AppViewModel = viewModel()
        val state by vm.ui.collectAsStateWithLifecycle()
        val editorScroll = key(state.draft?.id) { rememberScrollState() }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
        val snackbar = remember { SnackbarHostState() }
        var confirmDiscard by rememberSaveable { mutableStateOf(false) }

        NoticeMessages(vm, snackbar) { if (phone.access) vm.list.setEnabled(true) else openAccessSettings() }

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
                    PageContent(pageState, vm, snackbar, pager, this@MainActivity, phone, themeMode, editorScroll, leave = ::leave)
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

    override fun changeTheme(mode: ThemeMode) {
        AppPrefs(this).themeMode = mode
        themeMode = mode
    }

    override fun changeLanguage(language: AppLanguage) {
        if (AppLanguage.current(this) == language) return
        language.apply(this)
        if (Build.VERSION.SDK_INT < 33) recreate()
    }

    override fun openAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    override fun allowBackgroundNotification() {
        if (Build.VERSION.SDK_INT >= 33 && !notificationPromptDismissed &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askToPostNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            BackgroundReplies.openAlertSettings(this)
        }
    }

    private fun readPhoneStatus() = PhoneStatus(
        access = ListenerConnection.accessGranted(this),
        unrestrictedBattery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
        replyAlertsAvailable = PendingReplies.alertsAvailable(this),
        backgroundAlertAvailable = BackgroundReplies.alertsAvailable(this),
    )

    override fun onResume() {
        super.onResume()
        phone = readPhoneStatus()
        ListenerConnection.requestConnection(applicationContext)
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
