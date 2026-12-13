package com.wareply.app.rules

import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.Base64

/** Per-chat entries keep membership checks independent of the total number of opt-outs. */
internal class OptOutStore(private val preferences: SharedPreferences) {
    fun contains(key: String): Boolean = synchronized(LOCK) {
        migrate()
        preferences.contains(storageKey(key))
    }

    fun read(): OptOuts = synchronized(LOCK) {
        migrate()
        readEntries()
    }

    fun stop(key: String, label: String, at: Long): Boolean = synchronized(LOCK) {
        if (contains(key)) return false
        preferences.edit { put(key, at, label) }
        true
    }

    fun resume(key: String) = synchronized(LOCK) {
        migrate()
        preferences.edit { remove(storageKey(key)) }
    }

    fun <T> update(change: (OptOuts) -> T): T = synchronized(LOCK) {
        migrate()
        val chats = readEntries()
        val before = chats.entries().associateBy { it.key }
        val result = change(chats)
        val after = chats.entries()
        val remaining = after.mapTo(HashSet()) { it.key }
        preferences.edit {
            before.keys.filterNot(remaining::contains).forEach { remove(storageKey(it)) }
            after.filter { before[it.key] != it }.forEach { put(it.key, it.at, it.label) }
        }
        result
    }

    private fun readEntries(): OptOuts {
        val entries = preferences.all.mapNotNull { (name, value) ->
            if (!name.startsWith(PREFIX) || value !is String) return@mapNotNull null
            val at = value.substringBefore('\t').toLongOrNull() ?: 0L
            val key = try {
                Base64.getUrlDecoder().decode(name.removePrefix(PREFIX)).toString(Charsets.UTF_8)
            } catch (_: IllegalArgumentException) {
                return@mapNotNull null
            }
            OptedOutChat(key, value.substringAfter('\t', ""), at)
        }
        return OptOuts().apply { entries.sortedBy { it.at }.forEach { add(it.key, it.label, it.at) } }
    }

    private fun migrate() {
        val legacy = preferences.getString(LEGACY, null) ?: return
        val entries = OptOuts.decode(legacy).entries()
        preferences.edit {
            entries.forEach { if (!preferences.contains(storageKey(it.key))) put(it.key, it.at, it.label) }
            remove(LEGACY)
        }
    }

    private fun SharedPreferences.Editor.put(key: String, at: Long, label: String) {
        putString(storageKey(key), "$at\t${ReplyLog.label(label)}")
    }

    private fun storageKey(key: String): String =
        PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(key.toByteArray(Charsets.UTF_8))

    private companion object {
        const val LEGACY = "opted_out_chats"
        const val PREFIX = "opted_out_chat:"
        val LOCK = Any()
    }
}
