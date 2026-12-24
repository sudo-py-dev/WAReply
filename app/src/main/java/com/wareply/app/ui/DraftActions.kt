// Describes rules to the AI and reviews what it wrote. Nothing is saved before the user adds it.
package com.wareply.app.ui

import android.content.Context
import com.wareply.app.rules.Backup
import com.wareply.app.rules.RuleCleaner
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleTree
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.DraftChecks
import com.wareply.app.web.WebClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DraftActions internal constructor(
    private val context: Context,
    private val writer: RuleWriter,
    private val backup: BackupActions,
    private val state: MutableStateFlow<UiState>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) {
    private var drafting: Job? = null

    /** Clears the describe page for a new run. An older run is dropped. */
    internal fun startFresh() {
        drafting?.cancel()
        drafting = null
        state.update { it.copy(pendingDraft = null, draftCall = DraftCall.Idle, draftRequest = DraftRequest()) }
    }

    /** Changes the description or style on the draft page; ignored while the AI works, so the request matches what was asked. */
    fun editRequest(transform: (DraftRequest) -> DraftRequest) = state.update {
        if (it.draftCall == DraftCall.Running) it else it.copy(draftRequest = transform(it.draftRequest))
    }

    fun editOriginalDescription() = state.update {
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
    fun generate() {
        val current = state.value
        val (description, style, history) = current.draftRequest
        if (current.draftCall == DraftCall.Running || current.pendingDraft != null || description.isBlank()) return
        val prefs = AiPrefs(context)
        val key = prefs.aiKey
        val endpoint = prefs.aiEndpoint
        val model = prefs.aiModel
        val existing = current.settings.rules.size
        state.update { it.copy(draftCall = DraftCall.Running) }
        drafting = scope.launch {
            val outcome = withContext(io) {
                AiDraft.generate(model, description, endpoint, existing, style, history) { body -> WebClient.probeRaw(endpoint, key, body) }
            }
            state.update { withDraftOutcome(it, outcome) }
        }
    }

    /** Removes one rule from the review, with its follow-ups. An empty review closes, back to the description. */
    fun remove(id: String) = state.update { s ->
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
    fun save() {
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
        backup.offerUndo(settings.rules)
        state.update {
            it.copy(
                pendingDraft = null,
                draftCall = DraftCall.Idle,
                screens = it.screens.filterNot { page -> page == Page.DRAFT || page == Page.DRAFT_RESULT || page == Page.WIZARD },
            )
        }
        writer.persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.DRAFT_ADDED)
    }
}
