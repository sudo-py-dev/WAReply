// Screen state for the rule list and a stack of open rule editors (a rule, then its follow-ups).
// All storage work runs off the main thread.
package com.wareply.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wareply.app.rules.Backup
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleCleaner
import com.wareply.app.rules.RuleDefaults
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.TextMatcher
import com.wareply.app.rules.WizardGoal
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.stats.Stats
import com.wareply.app.stats.StatsStore
import com.wareply.app.ui.home.withRuleEnabled
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.DraftChecks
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

class AppViewModel @JvmOverloads constructor(
    application: Application,
    /** Dispatcher for disk work; tests can pass their own. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : AndroidViewModel(application) {
    private val store = RuleStore(application)
    private val writes = Mutex()
    private val imports = Mutex()
    private val state = MutableStateFlow(UiState())
    private val statsStore = StatsStore(application)
    private val resolver = application.contentResolver

    private val saves = WriteTracker(RuleSettings())
    private var lastDeleted: List<Pair<Int, Rule>> = emptyList()
    private var lastCreated: String? = null
    private var beforeRestore: List<Rule>? = null
    private var drafting: Job? = null
    val ui: StateFlow<UiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            RuleStore.changes.collect { reloadSettings() }
        }
        refreshStats()
    }

    /** Reads the saved rules again, for changes made outside the screens (automation broadcasts). */
    fun refresh() {
        viewModelScope.launch { reloadSettings() }
    }

    private suspend fun reloadSettings() {
        writes.withLock {
            val settings = withContext(io) { store.read() }
            if (saves.reload(settings)) state.update { it.copy(loaded = true, settings = settings) }
        }
    }

    /**
     * Shows the change at once and writes it in the background. Controls stay enabled while
     * writing (disabling them made the whole list blink grey on every toggle); the mutex keeps
     * writes in order, and a failed write puts back what is on disk.
     */
    private fun persist(
        settings: RuleSettings,
        success: Notice? = null,
        changeEnabled: Boolean = false,
        after: (UiState) -> UiState = { it },
    ) {
        saves.start()
        state.update { it.copy(settings = settings, saving = true) }
        viewModelScope.launch {
            writes.withLock {
                val committed = withContext(io) {
                    if (changeEnabled) store.setEnabled(settings.enabled) else store.saveRules(settings.rules)
                }
                val rollback = saves.finish(committed ?: settings, committed != null)
                state.update {
                    if (committed != null) {
                        after(
                            it.copy(
                                loaded = true,
                                settings = if (saves.saving) it.settings else committed,
                                saving = saves.saving,
                                notice = success,
                            ),
                        )
                    } else {
                        it.copy(settings = rollback ?: it.settings, saving = saves.saving, notice = Notice.SAVE_FAILED)
                    }
                }
            }
        }
    }

    private fun updateTop(transform: (Draft) -> Draft) = state.update {
        if (it.stack.isEmpty()) it else it.copy(stack = it.stack.dropLast(1) + transform(it.stack.last()))
    }

    private fun upsert(rules: List<Rule>, rule: Rule): List<Rule> =
        if (rules.any { it.id == rule.id }) rules.map { if (it.id == rule.id) rule else it } else rules + rule

    fun setEnabled(enabled: Boolean) {
        val settings = state.value.settings
        persist(settings.copy(enabled = enabled && settings.rules.isNotEmpty()), changeEnabled = true)
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        val settings = state.value.settings
        persist(withRuleEnabled(settings, id, enabled))
    }

    /** Pauses a rule for [millis] from now, or resumes it when [millis] is 0. */
    fun snooze(id: String, millis: Long) {
        val until = if (millis <= 0) 0L else System.currentTimeMillis() + millis.coerceAtMost(Rule.MAX_SNOOZE_MS)
        val settings = state.value.settings
        persist(settings.copy(rules = settings.rules.map { if (it.id == id) it.copy(snoozedUntil = until) else it }))
    }

    fun move(id: String, offset: Int) {
        val settings = state.value.settings
        persist(settings.copy(rules = RuleTree.move(settings.rules, id, offset)))
    }

    /** Copies a top-level rule on its own; its follow-ups stay with the original. */
    fun duplicate(id: String) {
        val rules = state.value.settings.rules
        val index = rules.indexOfFirst { it.id == id }
        if (index < 0 || rules.size >= Rule.MAX_RULES) return
        val copy = rules[index].copy(id = UUID.randomUUID().toString())
        persist(state.value.settings.copy(rules = rules.toMutableList().apply { add(index + 1, copy) }))
    }

    /** Deletes a rule with all of its follow-ups, and closes any editor that showed one of them. */
    fun delete(id: String) {
        val settings = state.value.settings
        val removed = RuleTree.family(settings.rules, id)
        lastDeleted = settings.rules.withIndex().filter { it.value.id in removed }.map { it.index to it.value }
        if (lastDeleted.isEmpty()) {
            // Never saved: just close its editor.
            state.update { s -> s.copy(stack = s.stack.takeWhile { it.rule.id != id }) }
            return
        }
        val rules = settings.rules.filterNot { it.id in removed }
        persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.DELETED) { s ->
            s.copy(stack = s.stack.takeWhile { it.rule.id !in removed })
        }
    }

    fun undoDelete() {
        val restore = lastDeleted
        lastDeleted = emptyList()
        val rules = state.value.settings.rules.toMutableList()
        if (restore.isEmpty() || rules.size + restore.size > Rule.MAX_RULES) return
        restore.forEach { (index, rule) -> rules.add(index.coerceAtMost(rules.size), rule) }
        persist(state.value.settings.copy(rules = RuleTree.connected(rules)))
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
        persist(settings.copy(rules = upsert(settings.rules, rule)), savedNotice(settings.enabled)) { s -> s.copy(stack = s.stack.dropLast(1)) }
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
        persist(settings.copy(rules = upsert(upsert(settings.rules, parent), child))) { s ->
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

    /**
     * Saves a rule the wizard built, with the follow-up replies of a menu, and closes the wizard.
     * Every rule is checked like any saved rule.
     */
    fun addRule(rule: Rule, followUps: List<Rule> = emptyList()) {
        val clean = RuleCleaner.sanitize(rule)
        val children = followUps.map(RuleCleaner::sanitize)
        if ((listOf(clean) + children).any { RuleEngine.problems(it).isNotEmpty() }) return
        val settings = state.value.settings
        val updated = withNewRule(settings, clean, children) ?: return
        lastCreated = clean.id
        persist(updated, createdNotice(settings.enabled)) { s -> s.copy(screens = s.screens.filterNot { it == Page.WIZARD }) }
    }

    /** Opens the describe-a-rule page fresh, unless the rule list is already full. An older run is dropped. */
    fun openDraft() {
        if (state.value.settings.rules.size >= Rule.MAX_RULES) return
        drafting?.cancel()
        drafting = null
        state.update { it.copy(pendingDraft = null, draftCall = DraftCall.Idle, draftRequest = DraftRequest()) }
        openScreen(Page.DRAFT)
    }

    /** Changes the description or style on the draft page; ignored while the AI works, so the request matches what was asked. */
    fun editDraftRequest(transform: (DraftRequest) -> DraftRequest) = state.update {
        if (it.draftCall == DraftCall.Running) it else it.copy(draftRequest = transform(it.draftRequest))
    }

    fun editOriginalDraftDescription() = state.update {
        val request = it.draftRequest
        val original = request.history.firstOrNull()
        if (it.draftCall == DraftCall.Running || original == null) return@update it
        it.copy(draftCall = DraftCall.Idle, draftRequest = request.copy(description = original.message, history = emptyList()))
    }

    /**
     * Asks the user's AI provider for rules that do what the description says, in the chosen tone and
     * language. One unusable answer is sent back for a single fix. The result opens on its own page for
     * review; nothing is saved. A result that arrives after the user left the page is dropped.
     */
    fun generateDraft() {
        val current = state.value
        val (description, style, history) = current.draftRequest
        if (current.draftCall == DraftCall.Running || current.pendingDraft != null || description.isBlank()) return
        val prefs = AiPrefs(getApplication<Application>())
        val key = prefs.aiKey
        val endpoint = prefs.aiEndpoint
        val model = prefs.aiModel
        val existing = current.settings.rules.size
        state.update { it.copy(draftCall = DraftCall.Running) }
        drafting = viewModelScope.launch {
            val outcome = withContext(io) {
                AiDraft.generate(model, description, endpoint, existing, style, history) { body -> WebClient.probeRaw(endpoint, key, body) }
            }
            state.update { withDraftOutcome(it, outcome) }
        }
    }

    /** Removes one rule from the review, with its follow-ups. An empty review closes, back to the description. */
    fun removeDraftRule(id: String) = state.update { s ->
        val draft = s.pendingDraft ?: return@update s
        val gone = RuleTree.family(draft, id)
        // Check the draft with the links it will actually have after saving.
        val left = RuleCleaner.linked(draft.filterNot { it.id in gone })
        if (left.isEmpty()) withoutDraftResult(s) else s.copy(pendingDraft = left, draftCall = DraftCall.Idle)
    }

    /**
     * Adds the reviewed rules after the current ones, like a restore: fresh ids, follow-ups kept, one Undo.
     * Check again after removals: the remaining rules still need to fit and answer the menu choices they offer.
     * The wizard closes too when the page was opened from it.
     */
    fun saveDraft() {
        val draft = state.value.pendingDraft ?: return
        if (!DraftChecks.reviewIsValid(draft)) {
            state.update { it.copy(draftCall = DraftCall.Failed(AiDraft.Failure.INCOMPLETE_MENU)) }
            return
        }
        val settings = state.value.settings
        val rules = Backup.merge(settings.rules, draft)
        if (rules == null) {
            state.update { it.copy(draftCall = DraftCall.Failed(AiDraft.Failure.TOO_MANY)) }
            return
        }
        beforeRestore = settings.rules
        state.update {
            it.copy(
                pendingDraft = null,
                draftCall = DraftCall.Idle,
                screens = it.screens.filterNot { page -> page == Page.DRAFT || page == Page.DRAFT_RESULT || page == Page.WIZARD },
            )
        }
        persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.DRAFT_ADDED)
    }

    /** Closes the wizard and opens the full editor on the rule it built, to change more options before saving. */
    fun editWizardRule(rule: Rule) = state.update {
        it.copy(screens = it.screens.filterNot { page -> page == Page.WIZARD }, stack = listOf(Draft(rule, null)), notice = null)
    }

    /** Removes the rule the wizard just added, for the Undo on its snackbar. */
    fun undoCreate() {
        val id = lastCreated ?: return
        lastCreated = null
        persist(withoutNewRule(state.value.settings, id))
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

    /** Writes the statistics as CSV to a file the user picked, with rule names instead of ids. */
    fun exportStats(uri: Uri) {
        val names = state.value.settings.rules.associate { it.id to (it.name.ifBlank { TextMatcher.keywords(it.trigger).firstOrNull() }) }
        viewModelScope.launch {
            val text = withContext(io) { statsStore.read().toCsv { names[it] } }
            val written = writeText(uri, text)
            state.update { it.copy(notice = if (written) Notice.STATS_SAVED else Notice.STATS_FAILED) }
        }
    }

    private suspend fun writeText(uri: Uri, text: String): Boolean = withContext(io) {
        try {
            // "wt" truncates, so a shorter file never leaves old bytes behind.
            resolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /** Writes every rule to a file the user picked in the system file picker. */
    fun backUp(uri: Uri) {
        val text = Backup.export(state.value.settings.rules)
        viewModelScope.launch {
            val written = writeText(uri, text)
            state.update { it.copy(notice = if (written) Notice.BACKED_UP else Notice.BACKUP_FAILED) }
        }
    }

    /** Reads a backup file; the rules wait in [UiState.pendingRestore] until the user decides. */
    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            if (!imports.tryLock()) return@launch
            try {
                readBackupOnce(uri)
            } finally {
                imports.unlock()
            }
        }
    }

    private suspend fun readBackupOnce(uri: Uri) {
        val rules = withContext(io) {
            try {
                resolver.openInputStream(uri)?.use { input ->
                    // Read one byte past the limit to tell a full file from a cut-off one.
                    Backup.read(input.readNBytesCompat(Backup.MAX_BYTES + 1))
                }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        state.update {
            when {
                rules.isNullOrEmpty() -> it.copy(notice = Notice.RESTORE_INVALID)
                else -> it.copy(pendingRestore = rules)
            }
        }
    }

    fun cancelRestore() = state.update { it.copy(pendingRestore = null) }

    /** Replaces all rules with the backup, or adds the backup after the current rules. */
    fun restore(replace: Boolean) {
        val imported = state.value.pendingRestore ?: return
        val settings = state.value.settings
        val rules = if (replace) imported else Backup.merge(settings.rules, imported)
        if (rules == null) {
            state.update { it.copy(pendingRestore = null, notice = Notice.RESTORE_TOO_MANY) }
            return
        }
        beforeRestore = settings.rules
        state.update { it.copy(pendingRestore = null) }
        persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.RESTORED)
    }

    fun undoRestore() {
        val previous = beforeRestore ?: return
        beforeRestore = null
        val settings = state.value.settings
        persist(RuleSettings(previous, settings.enabled && previous.isNotEmpty()))
    }

    private companion object {
        /** InputStream.readNBytes needs Android 13; this works on every supported version. */
        fun InputStream.readNBytesCompat(limit: Int): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            while (out.size() < limit) {
                val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
                if (read < 0) break
                if (read == 0) throw IOException("Backup stream made no progress")
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }
}
