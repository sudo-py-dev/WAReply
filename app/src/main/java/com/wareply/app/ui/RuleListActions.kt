// What the rule list can do: switch, pause, move, copy, add and delete rules, with Undo.
package com.wareply.app.ui

import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleCleaner
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleTree
import com.wareply.app.ui.home.withRuleEnabled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class RuleListActions internal constructor(private val writer: RuleWriter, private val state: MutableStateFlow<UiState>) {
    private var lastDeleted: List<Pair<Int, Rule>> = emptyList()
    private var lastCreated: String? = null

    fun setEnabled(enabled: Boolean) {
        val settings = state.value.settings
        writer.persist(settings.copy(enabled = enabled && settings.rules.isNotEmpty()), changeEnabled = true)
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        val settings = state.value.settings
        writer.persist(withRuleEnabled(settings, id, enabled))
    }

    /** Pauses a rule for [millis] from now, or resumes it when [millis] is 0. */
    fun snooze(id: String, millis: Long) {
        val until = if (millis <= 0) 0L else System.currentTimeMillis() + millis.coerceAtMost(Rule.MAX_SNOOZE_MS)
        val settings = state.value.settings
        writer.persist(settings.copy(rules = settings.rules.map { if (it.id == id) it.copy(snoozedUntil = until) else it }))
    }

    fun move(id: String, offset: Int) {
        val settings = state.value.settings
        writer.persist(settings.copy(rules = RuleTree.move(settings.rules, id, offset)))
    }

    /** Copies a top-level rule on its own; its follow-ups stay with the original. */
    fun duplicate(id: String) {
        val rules = state.value.settings.rules
        val index = rules.indexOfFirst { it.id == id }
        if (index < 0 || rules.size >= Rule.MAX_RULES) return
        val copy = rules[index].copy(id = UUID.randomUUID().toString())
        writer.persist(state.value.settings.copy(rules = rules.toMutableList().apply { add(index + 1, copy) }))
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
        writer.persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.DELETED) { s ->
            s.copy(stack = s.stack.takeWhile { it.rule.id !in removed })
        }
    }

    fun undoDelete() {
        val restore = lastDeleted
        lastDeleted = emptyList()
        val rules = state.value.settings.rules.toMutableList()
        if (restore.isEmpty() || rules.size + restore.size > Rule.MAX_RULES) return
        restore.forEach { (index, rule) -> rules.add(index.coerceAtMost(rules.size), rule) }
        writer.persist(state.value.settings.copy(rules = RuleTree.connected(rules)))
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
        writer.persist(updated, createdNotice(settings.enabled)) { s -> s.copy(screens = s.screens.filterNot { it == Page.WIZARD }) }
    }

    /** Removes the rule the wizard just added, for the Undo on its snackbar. */
    fun undoCreate() {
        val id = lastCreated ?: return
        lastCreated = null
        writer.persist(withoutNewRule(state.value.settings, id))
    }
}
