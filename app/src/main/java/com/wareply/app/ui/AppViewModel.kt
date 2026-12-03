// Screen state for the rule list and the rule editor. All storage work runs off the main thread.
package com.wareply.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleStore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class Page {
    HOME,
    EDITOR,
    WHO,
    WHEN,
    DELAY,
    PAUSE,
}

enum class Notice {
    SAVED,
    SAVE_FAILED,
    DELETED,
}

data class UiState(
    val loaded: Boolean = false,
    val settings: RuleSettings = RuleSettings(),
    val page: Page = Page.HOME,
    val draft: Rule? = null,
    val original: Rule? = null,
    val problems: List<RuleProblem> = emptyList(),
    val saving: Boolean = false,
    val notice: Notice? = null,
) {
    val isNew: Boolean get() = original == null
    val dirty: Boolean get() = draft != null && draft != original
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RuleStore(application)
    private val writes = Mutex()
    private val state = MutableStateFlow(UiState())
    private var lastDeleted: Pair<Int, Rule>? = null
    val ui: StateFlow<UiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = withContext(Dispatchers.IO) { store.read() }
            state.update { it.copy(loaded = true, settings = settings) }
        }
    }

    private fun persist(settings: RuleSettings, success: Notice? = null, after: (UiState) -> UiState = { it }) {
        state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val saved = writes.withLock { withContext(Dispatchers.IO) { store.save(settings) } }
            state.update {
                if (saved) after(it.copy(settings = settings, saving = false, notice = success))
                else it.copy(saving = false, notice = Notice.SAVE_FAILED)
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        val settings = state.value.settings
        persist(settings.copy(enabled = enabled && settings.rules.isNotEmpty()))
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        val settings = state.value.settings
        persist(settings.copy(rules = settings.rules.map { if (it.id == id) it.copy(enabled = enabled) else it }))
    }

    fun move(id: String, offset: Int) {
        val rules = state.value.settings.rules.toMutableList()
        val from = rules.indexOfFirst { it.id == id }
        val to = from + offset
        if (from < 0 || to !in rules.indices) return
        rules.add(to, rules.removeAt(from))
        persist(state.value.settings.copy(rules = rules))
    }

    fun duplicate(id: String) {
        val rules = state.value.settings.rules
        val index = rules.indexOfFirst { it.id == id }
        if (index < 0 || rules.size >= Rule.MAX_RULES) return
        val copy = rules[index].copy(id = UUID.randomUUID().toString())
        persist(state.value.settings.copy(rules = rules.toMutableList().apply { add(index + 1, copy) }))
    }

    fun delete(id: String) {
        val settings = state.value.settings
        val index = settings.rules.indexOfFirst { it.id == id }
        if (index < 0) return
        lastDeleted = index to settings.rules[index]
        val rules = settings.rules.filterNot { it.id == id }
        persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.DELETED) {
            it.copy(page = Page.HOME, draft = null, original = null, problems = emptyList())
        }
    }

    fun undoDelete() {
        val (index, rule) = lastDeleted ?: return
        lastDeleted = null
        val rules = state.value.settings.rules.toMutableList()
        if (rules.size >= Rule.MAX_RULES) return
        rules.add(index.coerceAtMost(rules.size), rule)
        persist(state.value.settings.copy(rules = rules))
    }

    fun newRule() {
        if (state.value.settings.rules.size >= Rule.MAX_RULES) return
        state.update {
            it.copy(page = Page.EDITOR, draft = Rule(id = UUID.randomUUID().toString()), original = null,
                problems = emptyList(), notice = null)
        }
    }

    fun edit(id: String) {
        val rule = state.value.settings.rules.firstOrNull { it.id == id } ?: return
        state.update { it.copy(page = Page.EDITOR, draft = rule, original = rule, problems = emptyList(), notice = null) }
    }

    fun change(transform: (Rule) -> Rule) {
        state.update { current ->
            val draft = current.draft?.let(transform) ?: return@update current
            // Once a save was attempted, keep the shown problems in step with the edits.
            val problems = if (current.problems.isEmpty()) emptyList() else RuleEngine.problems(draft)
            current.copy(draft = draft, problems = problems)
        }
    }

    fun open(page: Page) = state.update { if (it.draft != null) it.copy(page = page) else it }

    /** Back from a condition page returns to the editor; from the editor it leaves the draft. */
    fun back() = state.update {
        when (it.page) {
            Page.HOME -> it
            Page.EDITOR -> it.copy(page = Page.HOME, draft = null, original = null, problems = emptyList())
            else -> it.copy(page = Page.EDITOR)
        }
    }

    fun save() {
        val current = state.value
        val draft = current.draft?.let(RuleStore::sanitize) ?: return
        val problems = RuleEngine.problems(draft)
        if (problems.isNotEmpty()) {
            state.update { it.copy(problems = problems) }
            return
        }
        val rules = current.settings.rules
        val updated = if (rules.any { it.id == draft.id }) rules.map { if (it.id == draft.id) draft else it } else rules + draft
        persist(current.settings.copy(rules = updated), Notice.SAVED) {
            it.copy(page = Page.HOME, draft = null, original = null, problems = emptyList())
        }
    }

    fun noticeShown() = state.update { it.copy(notice = null) }
}
