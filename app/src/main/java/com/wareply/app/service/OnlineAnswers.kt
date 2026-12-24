// Gets the answer of a rule that replies through a web address, Dialogflow, an AI or a sheet.
package com.wareply.app.service

import android.os.SystemClock
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.ReplyBuilder
import com.wareply.app.rules.Rule
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.AiReply
import com.wareply.app.web.DialogflowClient
import com.wareply.app.web.DialogflowPrefs
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetCache
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
import java.time.LocalDateTime
import java.util.Locale

/**
 * The texts to send; whether they are the rule's own replies standing in for an online answer that
 * failed; and whether a sheet answered from its older rows because it could not be read.
 */
internal class Answer(val texts: List<String>, val fallback: Boolean = false, val stale: Boolean = false)

internal class OnlineAnswers(private val aiPrefs: AiPrefs, private val agent: DialogflowPrefs) {
    private val network = SafeWorker()
    private val sheets = SheetCache(SystemClock::elapsedRealtime, WebClient::download)

    private fun sheetRows(url: String): List<SheetReply.Row> = sheets.rows(url)

    /**
     * Asks the online source of [rule] and gives the result to [deliver] on another thread. [ownTexts] stand in when it
     * fails. False when the rule has no online source ready, and then nothing is asked. [live] says whether the reply is still wanted.
     */
    fun ask(
        rule: Rule,
        chat: Conversation,
        body: String,
        now: Long,
        ownTexts: List<String>,
        locale: Locale,
        live: () -> Boolean,
        deliver: (Answer) -> Unit,
    ): Boolean {
        // The rule's own replies: as planned, or standing in for an online answer that did not come.
        val written = Answer(ownTexts, fallback = false)
        val failed = Answer(ownTexts, fallback = true)
        val webUrl = rule.webUrl
        if (WebReply.validUrl(webUrl)) {
            val payload = WebReply.payload(body, chat.sender, chat.title, chat.number, now, ruleLabel(rule))
            val headers = WebReply.headers(rule.webHeaders).orEmpty()
            network.run(failed, {
                WebClient.fetch(webUrl, payload, headers, live).let { Answer(WebReply.choose(it, ownTexts), fallback = it.isEmpty()) }
            }, deliver)
            return true
        }
        val dialogflow = if (rule.dialogflow) agent.dialogflowConfig() else null
        if (dialogflow != null) {
            network.run(failed, {
                DialogflowClient.ask(dialogflow, chat.key, body) { live() && dialogflow.matches(agent.dialogflowConfig()) }
                    ?.let { Answer(listOf(it)) } ?: failed
            }, deliver)
            return true
        }
        val ai = if (rule.aiPrompt.isNotBlank()) aiPrefs.aiConfig() else null
        if (ai != null && AiReply.ready(ai.key, ai.endpoint, ai.model, rule.aiPrompt)) {
            val request = AiReply.requestBody(ai.model, rule.aiPrompt, body, ai.endpoint)
            network.run(failed, {
                WebClient.ask(ai.endpoint, ai.key, request) { live() && aiPrefs.aiConfig() == ai }
                    ?.let { Answer(listOf(it)) } ?: failed
            }, deliver)
        } else if (SheetReply.validUrl(rule.sheetUrl)) {
            val sheetUrl = rule.sheetUrl.trim()
            network.run(failed, {
                if (!live()) return@run written
                // No rows means the sheet could not be read. A sheet without a matching row is a normal "no answer".
                val rows = sheetRows(sheetUrl)
                if (rows.isEmpty()) return@run failed
                // A sheet that could not be read answers from its older rows, and the log says so.
                val stale = sheets.failing(sheetUrl)
                SheetReply.find(rows, body)
                    ?.let { Answer(listOf(ReplyBuilder.fill(it, chat, body, LocalDateTime.now(), locale)), stale = stale) }
                    ?: Answer(ownTexts, stale = stale)
            }, deliver)
        } else {
            return false
        }
        return true
    }
}
