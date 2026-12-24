// Turns rules into a backup file and back. Backup files come from outside the app, so every
// import is size-limited and goes through the same checks as stored rules.
package com.wareply.app.rules

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.util.UUID

@Serializable
private data class BackupFile(val app: String = "", val version: Int = 0, val rules: List<Rule> = emptyList())

object Backup {
    const val APP = "WAReply"

    /** 2: a list of chats alone decides who gets replies. Rules from version 1 files go through [WhoReview]. */
    const val VERSION = 2

    /** Larger than any valid backup (50 rules at their limits), small enough to read at once. */
    const val MAX_BYTES = 1024 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = true
    }

    @OptIn(ExperimentalSerializationApi::class)
    private val draftJson = Json { allowTrailingComma = true }

    /** Web headers often hold a server token, so they never leave the phone in a backup file. */
    fun export(rules: List<Rule>): String =
        json.encodeToString(BackupFile.serializer(), BackupFile(APP, VERSION, rules.map { RuleCleaner.sanitize(it).copy(webHeaders = "") }))

    /**
     * The rules in a backup file's bytes, or null. Anything over [MAX_BYTES] or not valid UTF-8 is
     * refused rather than read with replacement characters.
     */
    fun read(bytes: ByteArray): List<Rule>? {
        if (bytes.size > MAX_BYTES) return null
        val text = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            return null
        }
        return read(text)
    }

    /** The rules in a backup, cleaned and connected, or null when it is not a WAReply backup. */
    fun read(raw: String): List<Rule>? {
        val file = decode(raw, json) ?: return null
        if (file.app != APP || file.version !in 1..VERSION || file.rules.any { !RuleCleaner.validIdentity(it) }) return null
        val rules = RuleCleaner.linked(
            RuleTree.connected(file.rules.take(Rule.MAX_RULES).distinctBy { it.id }.map(::clean)),
        )
        return if (file.version < 2) WhoReview.mark(rules) else rules
    }

    /** Reads the current backup shape without repairing missing links or dropping duplicate rules. */
    internal fun readDraft(raw: String): List<Rule>? {
        val file = decode(raw, draftJson) ?: return null
        return file.rules.takeIf { file.app == APP && file.version == VERSION && it.all(RuleCleaner::validIdentity) }
    }

    internal fun clean(rule: Rule): Rule = withoutNetwork(RuleCleaner.sanitize(rule))

    private fun decode(raw: String, format: Json): BackupFile? {
        // Some editors put a byte order mark in front of a file they save.
        val text = raw.removePrefix("\uFEFF")
        if (!boundedRuleJson(text, MAX_BYTES)) return null
        return try {
            format.decodeFromString(BackupFile.serializer(), text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * A backup file can come from anyone. Web, sheet, AI and Dialogflow settings would send the user's
     * incoming messages somewhere the user never chose, so imports drop them and the user sets
     * them again on purpose.
     */
    fun withoutNetwork(rule: Rule): Rule = rule.copy(webUrl = "", webHeaders = "", sheetUrl = "", aiPrompt = "", dialogflow = false)

    /**
     * Adds imported rules after the current ones. Imported rules get new ids, so importing the
     * same backup twice never mixes up two rules, and follow-ups keep their parents.
     * Returns null when the result would go over the rule limit.
     */
    fun merge(current: List<Rule>, imported: List<Rule>, newId: () -> String = { UUID.randomUUID().toString() }): List<Rule>? {
        if (current.size + imported.size > Rule.MAX_RULES) return null
        val ids = imported.associate { it.id to newId() }
        return current + imported.map { rule ->
            rule.copy(id = ids[rule.id] ?: newId(), parentId = rule.parentId?.let(ids::get), goTo = rule.goTo?.let(ids::get))
        }
    }
}
