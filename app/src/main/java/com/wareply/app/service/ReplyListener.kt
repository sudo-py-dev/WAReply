// Reads fresh WhatsApp notifications and answers through their own reply action.
package com.wareply.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleStore
import com.wareply.app.stats.StatsStore
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

class ReplyListener : NotificationListenerService() {
    private val store by lazy { RuleStore(applicationContext) }
    private val history by lazy { HistoryStore(applicationContext) }
    private val stats by lazy { StatsStore(applicationContext) }
    private val handler = Handler(Looper.getMainLooper())
    private val answered = LinkedHashMap<String, Long>()
    private val chatCooldown = LinkedHashMap<String, Long>()
    private val recentSends = ArrayDeque<Long>()
    private var connectedAt = Long.MAX_VALUE

    override fun onListenerConnected() {
        connectedAt = System.currentTimeMillis()
    }

    override fun onListenerDisconnected() {
        connectedAt = Long.MAX_VALUE
        handler.removeCallbacksAndMessages(null)
    }

    override fun onNotificationPosted(event: StatusBarNotification) {
        if (event.packageName !in WHATSAPP_PACKAGES) return
        val notification = event.notification
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val settings = store.read()
        if (!settings.enabled) return
        val incoming = read(notification) ?: return
        val (message, chat) = incoming

        val now = System.currentTimeMillis()
        if (message.timestamp < connectedAt || now - message.timestamp !in 0L..FRESH_MS) return
        if (message.timestamp <= (answered[event.key] ?: 0L)) return
        val body = message.text?.toString() ?: return
        if (body.isBlank() || body.length > Rule.MAX_MESSAGE) return
        stats.recordReceived()
        if (!allowed(chat.key)) return

        val rule = RuleEngine.select(settings.rules, chat, body, LocalDateTime.now(), now, history) ?: return
        val action = replyAction(event.packageName, notification) ?: return
        val plan = RuleEngine.plan(rule, chat, body, LocalDateTime.now(), Locale.getDefault(), Random.Default)
        if (plan.texts.isEmpty()) return

        remember(answered, event.key, message.timestamp)
        remember(chatCooldown, chat.key, SystemClock.elapsedRealtime())
        recentSends.addLast(SystemClock.elapsedRealtime())
        // A rule that is paused or answers first messages only must not fire twice while delayed.
        history.record(rule.id, chat.key, now)
        handler.postDelayed({ send(action, rule.id, plan.texts, 0) }, plan.delaySeconds * 1000L)
    }

    private fun read(notification: Notification): Pair<NotificationCompat.MessagingStyle.Message, Conversation>? =
        try {
            val extras = notification.extras
            if (!extras.containsKey(Notification.EXTRA_IS_GROUP_CONVERSATION)) {
                null
            } else {
                val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
                val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
                val latest = style?.messages?.lastOrNull()
                val sender = latest?.person
                if (style == null || sender == null || sender.name?.toString() == style.user.name?.toString()) {
                    null
                } else {
                    val number = sender.uri?.let(Uri::parse)?.takeIf { it.scheme == "tel" }
                        ?.schemeSpecificPart?.let(RuleEngine::phoneNumber)
                    val title = if (group) style.conversationTitle?.toString() else null
                    latest to Conversation(group, title, sender.name?.toString(), number)
                }
            }
        } catch (_: RuntimeException) {
            null
        }

    private fun replyAction(packageName: String, notification: Notification): ReplyAction? {
        val action = notification.actions.orEmpty().singleOrNull {
            it.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY
        } ?: return null
        val target = action.actionIntent ?: return null
        if (target.creatorPackage != packageName) return null
        val input = action.remoteInputs.orEmpty().singleOrNull { it.allowFreeFormInput } ?: return null
        return ReplyAction(target, input)
    }

    /** Guards against reply loops with another bot and against flooding WhatsApp. */
    private fun allowed(chatKey: String): Boolean {
        val elapsed = SystemClock.elapsedRealtime()
        if (chatCooldown[chatKey]?.let { elapsed - it < CHAT_COOLDOWN_MS } == true) return false
        while (recentSends.isNotEmpty() && elapsed - recentSends.first() > RATE_WINDOW_MS) recentSends.removeFirst()
        return recentSends.size < RATE_LIMIT
    }

    private fun send(action: ReplyAction, ruleId: String, texts: List<String>, index: Int) {
        if (index >= texts.size || !store.read().enabled) return
        try {
            val intent = Intent()
            val results = Bundle().apply { putCharSequence(action.input.resultKey, texts[index]) }
            RemoteInput.addResultsToIntent(arrayOf(action.input), intent, results)
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            action.target.send(this, 0, intent)
            // One answer counts once, however many messages it sends.
            if (index == 0) stats.recordReplied(ruleId)
            handler.postDelayed({ send(action, ruleId, texts, index + 1) }, BETWEEN_REPLIES_MS)
        } catch (_: PendingIntent.CanceledException) {
            // WhatsApp withdrew the action before the reply could be sent.
        } catch (_: SecurityException) {
            // The notification action is no longer available to this listener.
        }
    }

    private class ReplyAction(val target: PendingIntent, val input: RemoteInput)

    private companion object {
        val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
        const val FRESH_MS = 60_000L
        const val CHAT_COOLDOWN_MS = 5_000L
        const val RATE_WINDOW_MS = 60_000L
        const val RATE_LIMIT = 20
        const val BETWEEN_REPLIES_MS = 1_500L
        const val MAX_REMEMBERED = 256

        fun remember(map: LinkedHashMap<String, Long>, key: String, value: Long) {
            map[key] = value
            if (map.size > MAX_REMEMBERED) map.remove(map.keys.first())
        }
    }
}
