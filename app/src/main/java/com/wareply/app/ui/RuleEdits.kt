// Changes to the rule list and what the user is told about them. Pure logic, so it can be tested.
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

/** The notice after the wizard saved a rule: with automation off it points at the switch instead of offering undo. */
fun createdNotice(automationOn: Boolean): Notice = if (automationOn) Notice.CREATED else Notice.CREATED_OFF

/**
 * [settings] with [rule] and its [followUps] added at the end, or null when an id is already taken
 * or they don't all fit. A menu from the wizard is saved this way, in one go.
 */
internal fun withNewRule(settings: RuleSettings, rule: Rule, followUps: List<Rule> = emptyList()): RuleSettings? {
    val added = listOf(rule) + followUps
    val taken = settings.rules.mapTo(mutableSetOf()) { it.id }
    val fresh = added.map { it.id }.distinct().size == added.size && added.none { it.id in taken }
    return if (!fresh || settings.rules.size + added.size > Rule.MAX_RULES) null else settings.copy(rules = settings.rules + added)
}

/** [settings] without [id] and its follow-ups. Automation turns itself off when no rule is left, as after a delete. */
internal fun withoutNewRule(settings: RuleSettings, id: String): RuleSettings {
    val rules = settings.rules.filterNot { it.id == id || it.parentId == id }
    return RuleSettings(rules, settings.enabled && rules.isNotEmpty())
}

/**
 * Rules open for review. Questions and failures stay on the describe page.
 */
internal fun withDraftOutcome(state: UiState, outcome: AiDraft.Outcome): UiState = if (state.screens.lastOrNull() != Page.DRAFT) {
    state.copy(draftCall = DraftCall.Idle)
} else {
    when (outcome) {
        is AiDraft.Outcome.Ready ->
            state.copy(draftCall = DraftCall.Idle, pendingDraft = outcome.rules, screens = state.screens + Page.DRAFT_RESULT)

        is AiDraft.Outcome.Question -> {
            val request = state.draftRequest
            val exchange = AiDraft.Exchange(request.description, outcome.text)
            state.copy(draftCall = DraftCall.Idle, draftRequest = request.copy(description = "", history = request.history + exchange))
        }

        is AiDraft.Outcome.Failed -> state.copy(draftCall = DraftCall.Failed(outcome.failure))
    }
}

/** [state] with the results page closed and its rules dropped unsaved; the description waits on the describe page. */
internal fun withoutDraftResult(state: UiState): UiState =
    state.copy(pendingDraft = null, draftCall = DraftCall.Idle, screens = state.screens.filterNot { it == Page.DRAFT_RESULT })

/** The notice after a save: it points at the switch when automation is still off, so a saved rule is never silently idle. */
fun savedNotice(automationOn: Boolean): Notice = if (automationOn) Notice.SAVED else Notice.SAVED_OFF

/**
 * The follow-up the quick form describes: [existing] with a new answer and first reply, or a new exact-match
 * follow-up of [parentId] with [newId]. Null when the answer or reply is missing or too long.
 */
internal fun quickFollowUp(parentId: String, existing: Rule?, newId: String, answer: String, reply: String): Rule? {
    val child = if (existing == null) {
        RuleWizard.followUp(parentId, newId, answer, reply)
    } else {
        RuleStore.sanitize(existing.copy(trigger = answer.trim(), replies = listOf(reply) + existing.replies.drop(1)))
    }
    return child.takeIf { RuleEngine.problems(it).isEmpty() }
}

/**
 * Problems on top of the pure [RuleEngine.problems], for checks that need the web code: a sheet
 * link that is not a Google Sheets publish or export link may not be saved.
 */
internal fun sheetProblems(rule: Rule): List<RuleProblem> =
    if (rule.sheetUrl.isNotBlank() && !SheetReply.validUrl(rule.sheetUrl)) {
        listOf(RuleProblem.SHEET_INVALID)
    } else {
        emptyList()
    }

/** All problems that keep [rule] from being saved. */
internal fun ruleProblems(rule: Rule): List<RuleProblem> = RuleEngine.problems(rule) + sheetProblems(rule)
