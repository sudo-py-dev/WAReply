// Tells the user's own log address and the chosen automation app about a sent reply.
package com.wareply.app.service

import android.content.Context
import android.content.Intent
import com.wareply.app.automation.Automation
import com.wareply.app.automation.AutomationPrefs
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.Rule
import com.wareply.app.rules.TextMatcher
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply

internal class ReplyReports(private val context: Context, private val prefs: ReplyPrefs, private val automation: AutomationPrefs) {
    /** Sends a copy of the reply to the user's own log address, when one is set. Never delays the reply. */
    fun logReply(body: String, texts: List<String>, chat: Conversation, rule: Rule) {
        val url = prefs.logUrl
        if (!WebReply.validUrl(url)) return
        val payload = WebReply.logPayload(
            body, texts.joinToString("\n"), chat.sender, chat.title, chat.number, ruleLabel(rule), System.currentTimeMillis(),
        )
        // Its own queue: a slow log address must never hold up the servers that write replies.
        logNetwork.run(Unit, { WebClient.post(url, payload) }, {})
    }

    /** Tells the app the user chose, if any, that a reply went out. Never carries names or text. */
    fun announce(chat: Conversation, rule: Rule) {
        val spec = Automation.replied(automation.automationEvents, ruleLabel(rule), chat.group, System.currentTimeMillis()) ?: return
        try {
            val intent = Intent(spec.action).setPackage(spec.packageName)
            intent.putExtra(Automation.EXTRA_RULE, spec.rule)
            intent.putExtra(Automation.EXTRA_GROUP, spec.group)
            intent.putExtra(Automation.EXTRA_TIME, spec.timeMillis)
            context.sendBroadcast(intent)
        } catch (_: RuntimeException) {
            // The chosen app is missing or refuses the broadcast; the reply was already sent.
        }
    }

    private companion object {
        /** One worker with a short queue for the reply log; when it is full a log copy is skipped, never a reply. */
        private val logNetwork = SafeWorker(SafeWorker.pool("WAReply log", threads = 1, queue = 8))
    }
}

/** The name shown in the log: the rule's own name, or its first keyword. */
internal fun ruleLabel(rule: Rule): String =
    rule.name.ifBlank { TextMatcher.keywords(rule.trigger).firstOrNull().orEmpty() }
