// What the screens show: the open pages, the rule being edited and the notices.
package com.wareply.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wareply.app.rules.Backup
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleDefaults
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.RuleWizard
import com.wareply.app.rules.WizardGoal
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.stats.Stats
import com.wareply.app.stats.StatsStore
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID

enum class Page {
    HOME,
    EDITOR,
    WHO,
    WHEN,
    DELAY,
    RULE_DEFAULTS,
    REPLY_SAFEGUARDS,
    OPTED_OUT,
    CHAT_APPS,
    PAUSE,
    FOLLOW_UPS,
    TIME_LIMIT,
    MORE,
    STATS,
    SETTINGS,
    LOG,
    CHECK,
    BATTERY,
    AUTOMATION,
    AUTOMATION_CONTROL,
    AUTOMATION_EVENTS,
    ABOUT,
    CRASH_REPORT,
    AI,
    DIALOGFLOW,
    PRIVACY,
    LICENSES,
    WIZARD,
    DRAFT,
    DRAFT_RESULT,
}

enum class Notice {
    SAVED,
    SAVED_OFF,
    SAVE_FAILED,
    DELETED,
    BACKED_UP,
    BACKUP_FAILED,
    RESTORED,
    RESTORE_INVALID,
    RESTORE_TOO_MANY,
    STATS_SAVED,
    STATS_FAILED,
    CREATED,
    CREATED_OFF,
    DRAFT_ADDED,
}

/** The describe-a-rule call: nothing yet, waiting for the provider, or a failure the user can act on. */
sealed interface DraftCall {
    data object Idle : DraftCall
    data object Running : DraftCall
    data class Failed(val failure: AiDraft.Failure) : DraftCall
}

/** What the user typed and chose on the describe page. Kept here, so it is still there after a look at the results. */
data class DraftRequest(
    val description: String = "",
    val style: AiDraft.Style = AiDraft.Style(),
    val history: List<AiDraft.Exchange> = emptyList(),
)

/** One open editor: the rule being edited, as it was when opened, and the page shown. */
data class Draft(
    val rule: Rule,
    val original: Rule?,
    val initial: Rule = rule,
    val page: Page = Page.EDITOR,
    val problems: List<RuleProblem> = emptyList(),
)

data class UiState(
    val loaded: Boolean = false,
    val settings: RuleSettings = RuleSettings(),
    val stack: List<Draft> = emptyList(),
    val saving: Boolean = false,
    val notice: Notice? = null,
    /** Statistics, loaded while the statistics page is open. */
    val stats: Stats? = null,
    /** The last statistics read, kept while the statistics page is closed so swiping to it shows numbers at once. */
    val statsCache: Stats? = null,
    /** Rules read from a backup file, waiting for the user to choose Replace or Add. */
    val pendingRestore: List<Rule>? = null,
    /** Settings and its sub-pages, opened from the rule list. */
    val screens: List<Page> = emptyList(),
    /** The goal chosen on the rule list before the wizard opened, so it starts at the next question. */
    val wizardGoal: WizardGoal? = null,
    /** Rules the AI made from a description, waiting for the user to review them on the draft page. */
    val pendingDraft: List<Rule>? = null,
    /** The AI call behind the draft page. It lives here, so turning the phone keeps it running. */
    val draftCall: DraftCall = DraftCall.Idle,
    /** The description and style on the draft page. */
    val draftRequest: DraftRequest = DraftRequest(),
) {
    private val top: Draft? get() = stack.lastOrNull()
    val page: Page get() = top?.page ?: screens.lastOrNull() ?: if (stats != null) Page.STATS else Page.HOME
    val draft: Rule? get() = top?.rule
    val problems: List<RuleProblem> get() = top?.problems.orEmpty()
    val isNew: Boolean get() = top?.original == null
    val dirty: Boolean get() = top?.let { it.rule != (it.original ?: it.initial) } == true

    /** The rule the open follow-up answers after, from the editor below it or saved rules. */
    val parent: Rule?
        get() {
            val id = draft?.parentId ?: return null
            return stack.dropLast(1).lastOrNull { it.rule.id == id }?.rule ?: settings.rules.firstOrNull { it.id == id }
        }

    val topLevel: List<Rule> get() = settings.rules.filter { !it.isFollowUp }

    fun followUps(id: String): List<Rule> = RuleTree.children(settings.rules, id)

    /** How deep the open rule sits: 0 for a top-level rule. */
    val depth: Int get() = (stack.size - 1).coerceAtLeast(0)
}
