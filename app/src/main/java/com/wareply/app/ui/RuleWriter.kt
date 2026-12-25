// Saves rule changes in the background and keeps the screen in step with what is on disk.
package com.wareply.app.ui

import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class RuleWriter(
    private val store: RuleStore,
    private val state: MutableStateFlow<UiState>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) {
    private val writes = Mutex()
    private val saves = WriteTracker(RuleSettings())

    suspend fun reload() {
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
    fun persist(
        settings: RuleSettings,
        success: Notice? = null,
        changeEnabled: Boolean = false,
        after: (UiState) -> UiState = { it },
    ) {
        saves.start()
        state.update { it.copy(settings = settings, saving = true) }
        scope.launch {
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
}
