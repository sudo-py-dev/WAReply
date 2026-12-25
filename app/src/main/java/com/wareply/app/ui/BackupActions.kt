// Writes backups and statistics to files the user picks, and restores rules from a backup.
package com.wareply.app.ui

import android.content.ContentResolver
import android.net.Uri
import com.wareply.app.rules.Backup
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.TextMatcher
import com.wareply.app.stats.StatsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

class BackupActions internal constructor(
    private val resolver: ContentResolver,
    private val writer: RuleWriter,
    private val statsStore: StatsStore,
    private val state: MutableStateFlow<UiState>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) {
    private val imports = Mutex()
    private var beforeRestore: List<Rule>? = null

    /** Remembers [rules] as they are before a restore or a draft changes them. */
    internal fun offerUndo(rules: List<Rule>) {
        beforeRestore = rules
    }

    /** Writes the statistics as CSV to a file the user picked, with rule names instead of ids. */
    fun exportStats(uri: Uri) {
        val names = state.value.settings.rules.associate { it.id to (it.name.ifBlank { TextMatcher.keywords(it.trigger).firstOrNull() }) }
        scope.launch {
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
        scope.launch {
            val written = writeText(uri, text)
            state.update { it.copy(notice = if (written) Notice.BACKED_UP else Notice.BACKUP_FAILED) }
        }
    }

    /** Reads a backup file; the rules wait in [UiState.pendingRestore] until the user decides. */
    fun readBackup(uri: Uri) {
        scope.launch {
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
        offerUndo(settings.rules)
        state.update { it.copy(pendingRestore = null) }
        writer.persist(RuleSettings(rules, settings.enabled && rules.isNotEmpty()), Notice.RESTORED)
    }

    fun undoRestore() {
        val previous = beforeRestore ?: return
        beforeRestore = null
        val settings = state.value.settings
        writer.persist(RuleSettings(previous, settings.enabled && previous.isNotEmpty()))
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
