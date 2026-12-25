// Moves between the pages and edits the open rule. Lists, drafts and backups have their own classes.
package com.wareply.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleCleaner
import com.wareply.app.rules.RuleDefaults
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.WizardGoal
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.stats.Stats
import com.wareply.app.stats.StatsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class AppViewModel @JvmOverloads constructor(
    application: Application,
    /** Dispatcher for disk work; tests can pass their own. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : AndroidViewModel(application) {
    private val state = MutableStateFlow(UiState())
    private val statsStore = StatsStore(application)
    private val writer = RuleWriter(RuleStore(application), state, viewModelScope, io)
    val ui: StateFlow<UiState> = state.asStateFlow()

    val list = RuleListActions(writer, state)
    val backup = BackupActions(application.contentResolver, writer, statsStore, state, viewModelScope, io)
    val drafts = DraftActions(application, writer, backup, state, viewModelScope, io)

    init {
        viewModelScope.launch {
            RuleStore.changes.collect { writer.reload() }
        }
        refreshStats()
    }

    /** Reads the saved rules again, for changes made outside the screens (automation broadcasts). */
    fun refresh() {
        viewModelScope.launch { writer.reload() }
    }

    private fun updateTop(transform: (Draft) -> Draft) = state.update {
        if (it.stack.isEmpty()) it else it.copy(stack = it.stack.dropLast(1) + transform(it.stack.last()))
    }

    fun newRule() {
        if (state.value.settings.rules.size >= Rule.MAX_RULES) return
        state.update {
            val rule = Rule(id = UUID.randomUUID().toString())
            val draft = Draft(RuleDefaults.apply(rule, ReplyPrefs(getApplication<Application>()).ruleDefaults), null)
            // From the wizard's "blank rule" link the wizard closes, so leaving the editor returns to the list.
            it.copy(stack = listOf(draft), screens = it.screens.filterNot { page -> page == Page.WIZARD }, notice = null)
        }
    }

    /** Opens the editor on a new rule that starts from [rule], such as a template. It is saved only when the user saves it. */
    fun newRule(rule: Rule) {
        if (state.value.settings.rules.size >= Rule.MAX_RULES) return
        state.update { it.copy(stack = listOf(Draft(rule, null)), notice = null) }
    }

    fun edit(id: String) {
        val rule = state.value.settings.rules.firstOrNull { it.id == id } ?: return
        state.update { s ->
            val draft = Draft(rule, rule)
            // From the list, start a fresh stack; from a follow-ups page, open on top of the parent.
            s.copy(stack = if (s.stack.isEmpty()) listOf(draft) else s.stack + draft, notice = null)
        }
    }

    fun change(transform: (Rule) -> Rule) = updateTop { draft ->
        val rule = transform(draft.rule)
        // Once a save was attempted, keep the shown problems in step with the edits.
        draft.copy(rule = rule, problems = if (draft.problems.isEmpty()) emptyList() else ruleProblems(rule))
    }

    fun open(page: Page) = updateTop { it.copy(page = page) }

    /** Back from a condition page returns to the editor; from an editor it closes that rule. */
    fun back() = state.update { s ->
        val top = s.stack.lastOrNull()
            ?: return@update when {
                // Leaving the results drops them unsaved; the description is still there to change.
                s.screens.lastOrNull() == Page.DRAFT_RESULT -> withoutDraftResult(s)

                s.screens.isNotEmpty() -> s.copy(screens = s.screens.dropLast(1))

                else -> s.copy(stats = null)
            }
        if (top.page != Page.EDITOR) {
            s.copy(stack = s.stack.dropLast(1) + top.copy(page = Page.EDITOR))
        } else {
            s.copy(stack = s.stack.dropLast(1))
        }
    }

    /** Checks the open rule. Returns it ready to store, or null after showing what to fix. */
    private fun validated(): Rule? {
        val draft = state.value.stack.lastOrNull() ?: return null
        val rule = RuleCleaner.sanitize(draft.rule)
        val problems = ruleProblems(rule)
        if (problems.isNotEmpty()) {
            updateTop { it.copy(problems = problems, page = Page.EDITOR) }
            return null
        }
        return rule
    }

    fun save() {
        val rule = validated() ?: return
        val settings = state.value.settings
        if (settings.rules.none { it.id == rule.id } && settings.rules.size >= Rule.MAX_RULES) return
        writer.persist(settings.copy(rules = upsert(settings.rules, rule)), savedNotice(settings.enabled)) { s -> s.copy(stack = s.stack.dropLast(1)) }
    }

    /**
     * Adds a follow-up, or changes the follow-up [id], from the quick form: what the person sends and
     * the reply. Only the first reply is edited here, so extra replies set in the full editor stay.
     * The open rule is saved first, since a follow-up needs a stored parent. Returns false when the
     * follow-up can't be saved, so the form stays open.
     */
    fun saveFollowUp(id: String?, answer: String, reply: String): Boolean {
        val parent = validated() ?: return false
        val settings = state.value.settings
        val existing = id?.let { childId -> settings.rules.firstOrNull { it.id == childId && it.parentId == parent.id } }
        if (existing == null) {
            if (settings.rules.size + (if (settings.rules.none { it.id == parent.id }) 2 else 1) > Rule.MAX_RULES) return false
            if (state.value.depth >= Rule.MAX_DEPTH) return false
        }
        val child = quickFollowUp(parent.id, existing, UUID.randomUUID().toString(), answer, reply) ?: return false
        persistFollowUp(settings, parent, child)
        return true
    }

    private fun persistFollowUp(settings: RuleSettings, parent: Rule, child: Rule) =
        writer.persist(settings.copy(rules = upsert(upsert(settings.rules, parent), child))) { s ->
            // The parent is stored now, so its editor no longer counts as new or changed.
            val top = s.stack.lastOrNull()
            if (top == null || top.rule.id != parent.id) s else s.copy(stack = s.stack.dropLast(1) + top.copy(rule = parent, original = parent))
        }

    /**
     * Changes a stored follow-up of the open rule with [edit], saving the open rule first like [saveFollowUp].
     * Returns false when the follow-up is not found or the result is not valid, so its form stays open.
     */
    fun changeFollowUp(id: String, edit: (Rule) -> Rule): Boolean {
        val parent = validated() ?: return false
        val settings = state.value.settings
        val existing = settings.rules.firstOrNull { it.id == id && it.parentId == parent.id } ?: return false
        val child = RuleCleaner.sanitize(edit(existing))
        if (RuleEngine.problems(child).isNotEmpty()) return false
        persistFollowUp(settings, parent, child)
        return true
    }

    fun noticeShown() = state.update { it.copy(notice = null) }

    /** Opens the step-by-step setup, unless the rule list is already full. A [goal] skips the first question. */
    fun openWizard(goal: WizardGoal? = null) {
        if (state.value.settings.rules.size >= Rule.MAX_RULES) return
        state.update { it.copy(wizardGoal = goal) }
        openScreen(Page.WIZARD)
    }

    /** Opens the describe-a-rule page fresh, unless the rule list is already full. An older run is dropped. */
    fun openDraft() {
        if (state.value.settings.rules.size >= Rule.MAX_RULES) return
        drafts.startFresh()
        openScreen(Page.DRAFT)
    }

    /** Closes the wizard and opens the full editor on the rule it built, to change more options before saving. */
    fun editWizardRule(rule: Rule) = state.update {
        it.copy(screens = it.screens.filterNot { page -> page == Page.WIZARD }, stack = listOf(Draft(rule, null)), notice = null)
    }

    /** Opens a screen on top of the current screen. */
    fun openScreen(page: Page) = state.update {
        if (it.stack.isEmpty() && it.screens.lastOrNull() != page) it.copy(screens = it.screens + page) else it
    }

    /** Switches between the main tabs. Does nothing while a rule is open. */
    fun openTab(page: Page) {
        if (state.value.stack.isNotEmpty()) return
        when (page) {
            Page.SETTINGS -> state.update { it.copy(screens = listOf(Page.SETTINGS), stats = null) }

            Page.STATS -> {
                // The tab is current at once, with empty numbers until the saved ones arrive, so the pager and
                // the selected tab never disagree while a fast swipe is still settling.
                state.update { it.copy(screens = emptyList(), stats = it.stats ?: it.statsCache ?: Stats()) }
                openStats()
            }

            else -> state.update { it.copy(screens = emptyList(), stats = null) }
        }
    }

    fun openStats() = refreshStats()

    /** Reads the saved numbers into the cache, and into the open page if the statistics tab is still the one open. */
    private fun refreshStats() {
        viewModelScope.launch {
            val stats = withContext(io) { statsStore.read() }
            // A late read must not bring the page back after the user left it.
            state.update { if (it.stack.isEmpty() && it.stats != null) it.copy(stats = stats, statsCache = stats) else it.copy(statsCache = stats) }
        }
    }

    fun resetStats() {
        viewModelScope.launch {
            withContext(io) { statsStore.clear() }
            state.update { if (it.stats != null) it.copy(stats = Stats(), statsCache = Stats()) else it.copy(statsCache = Stats()) }
        }
    }
}
