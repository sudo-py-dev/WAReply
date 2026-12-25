// Shows the screen of the open page.
package com.wareply.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.wareply.app.AppLanguage
import com.wareply.app.ThemeMode
import com.wareply.app.crash.CrashReportScreen
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.TabPager
import com.wareply.app.ui.TabSwipe
import com.wareply.app.ui.draft.DraftResultScreen
import com.wareply.app.ui.draft.DraftScreen
import com.wareply.app.ui.editor.DelayScreen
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
import com.wareply.app.ui.stats.StatsScreen
import com.wareply.app.ui.wizard.RuleWizardScreen

/** What the screens ask the activity to do on the phone. */
internal interface PhoneActions {
    fun openAccessSettings()
    fun allowBackgroundNotification()
    fun changeTheme(mode: ThemeMode)
    fun changeLanguage(language: AppLanguage)
}

@Composable
internal fun PageContent(
    pageState: UiState,
    vm: AppViewModel,
    snackbar: SnackbarHostState,
    pager: PagerState,
    actions: PhoneActions,
    phone: PhoneStatus,
    themeMode: ThemeMode,
    editorScroll: ScrollState,
    leave: () -> Unit,
) {
    val page = pageState.page
    val draft = pageState.draft
    when {
        TabSwipe.isTab(page) && draft == null -> TabPager(pager, page, vm::openTab) { tab ->
            when (tab) {
                Page.STATS -> StatsScreen(pageState, vm, snackbar)

                Page.SETTINGS -> SettingsScreen(
                    phone, vm, actions::openAccessSettings, actions::allowBackgroundNotification, themeMode, actions::changeTheme, actions::changeLanguage,
                )

                else -> HomeScreen(pageState, phone, snackbar, vm, actions::openAccessSettings, actions::allowBackgroundNotification)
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

        page == Page.CHECK -> CheckupScreen(pageState, phone, vm, actions::openAccessSettings)

        page == Page.PRIVACY -> PrivacyScreen(vm::back)

        page == Page.LICENSES -> LicensesScreen(vm::back)

        page == Page.HOME || draft == null -> HomeScreen(pageState, phone, snackbar, vm, actions::openAccessSettings, actions::allowBackgroundNotification)

        page == Page.EDITOR -> {
            val pageScroll = remember(draft.id) { editorScroll }
            EditorScreen(pageState, snackbar, vm, pageScroll, leave)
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
