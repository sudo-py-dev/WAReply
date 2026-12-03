// Replies through WhatsApp's own notification action for fresh messages.
package com.wareply.app

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

class ReplyListener : NotificationListenerService() {
    private val store by lazy { RuleStore(applicationContext) }
    private val answered = LinkedHashMap<String, Long>()
    private var lastReply: Long? = null
    private var connectedAt = Long.MAX_VALUE

    override fun onListenerConnected() {
        connectedAt = System.currentTimeMillis()
    }

    override fun onListenerDisconnected() {
        connectedAt = Long.MAX_VALUE
    }

    override fun onNotificationPosted(event: StatusBarNotification) {
        if (event.packageName != WHATSAPP) return
        val notification = event.notification
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val settings = store.read()
        if (!settings.enabled) return

        val (message, chat) = try {
            val extras = notification.extras
            if (!extras.containsKey(Notification.EXTRA_IS_GROUP_CONVERSATION)) return
            val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
            val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
                ?: return
            val latest = style.messages.lastOrNull() ?: return
            val sender = latest.person ?: return
            if (sender.name?.toString() == style.user.name?.toString()) return
            val phoneUri = sender.uri?.let(Uri::parse)
            val number = phoneUri?.takeIf { it.scheme == "tel" }
                ?.schemeSpecificPart?.let(ReplyRule::phoneNumber)
            latest to Conversation(group, style.conversationTitle?.toString(), number)
        } catch (_: RuntimeException) {
            return
        }

        val now = System.currentTimeMillis()
        if (message.timestamp < connectedAt || now - message.timestamp !in 0L..60_000L) return
        if (message.timestamp <= (answered[event.key] ?: 0L)) return
        val elapsed = SystemClock.elapsedRealtime()
        if (lastReply?.let { elapsed - it < 30_000L } == true) return
        val body = message.text ?: return
        if (body.isBlank() || body.length > ReplyRule.MAX_MESSAGE) return
        val rule = ReplyRule.select(settings.rules, chat, body.toString()) ?: return

        val action = notification.actions.orEmpty().singleOrNull {
            it.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY
        } ?: return
        val target = action.actionIntent ?: return
        if (target.creatorPackage != WHATSAPP) return
        val input = action.remoteInputs.orEmpty().singleOrNull { it.allowFreeFormInput } ?: return

        try {
            val intent = Intent()
            val results = Bundle().apply { putCharSequence(input.resultKey, rule.reply) }
            RemoteInput.addResultsToIntent(arrayOf(input), intent, results)
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            target.send(this, 0, intent)
            lastReply = elapsed
            answered[event.key] = message.timestamp
            if (answered.size > 256) answered.remove(answered.keys.first())
        } catch (_: PendingIntent.CanceledException) {
            // WhatsApp withdrew the action before the response could be sent.
        } catch (_: SecurityException) {
            // The notification action is no longer available to this listener.
        }
    }

    private companion object {
        const val WHATSAPP = "com.whatsapp"
    }
}
