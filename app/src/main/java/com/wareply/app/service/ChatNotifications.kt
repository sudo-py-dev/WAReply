// Reads a chat notification, and hands a reply to its Reply button.
package com.wareply.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.os.BundleCompat
import com.wareply.app.rules.ChatMatcher
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.OwnMessage
import com.wareply.app.rules.Rule

internal object ChatNotifications {
    class Incoming(
        val latest: NotificationCompat.MessagingStyle.Message,
        val messages: List<NotificationCompat.MessagingStyle.Message>,
        val userKey: String?,
        val chat: Conversation,
    )

    fun NotificationCompat.MessagingStyle.Message.incomingTo(userKey: String?): Boolean {
        val sender = person
        return OwnMessage.isIncoming(sender != null, sender?.key, userKey)
    }

    /** The chat messages in [notification], or null when it is not one a rule may answer. */
    fun read(ownPackage: String, packageName: String, notification: Notification): Incoming? {
        return try {
            val extras = notification.extras
            if (extras == null || !extras.containsKey(Notification.EXTRA_IS_GROUP_CONVERSATION) ||
                (packageName == ownPackage && !extras.getBoolean(FAKE_CHAT_EXTRA))
            ) {
                null
            } else {
                val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
                val messages = BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Bundle::class.java)
                if (messages == null || messages.size !in 1..MAX_NOTIFICATION_MESSAGES) return null
                val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification) ?: return null
                val latest = style.messages.lastOrNull() ?: return null
                val sender = style.messages.lastOrNull { it.incomingTo(style.user.key) }?.person
                val name = sender?.name
                val user = style.user.name
                val title = style.conversationTitle
                if (sender == null || name.exceedsNameLimit() || user.exceedsNameLimit() || (group && title.exceedsNameLimit())) {
                    null
                } else {
                    val number = sender.uri?.takeIf { it.length <= Rule.MAX_NAME_ENTRY }?.let(Uri::parse)?.takeIf { it.scheme == "tel" }
                        ?.schemeSpecificPart?.let(ChatMatcher::phoneNumber)
                    val id = (NotificationCompat.getShortcutId(notification) ?: NotificationCompat.getLocusId(notification)?.id)
                        ?.takeIf { it.isNotBlank() && it.length <= Conversation.MAX_ID }
                    val chat = Conversation(
                        group, if (group) title?.toString() else null, name?.toString(), number, ChatPackages.kind(packageName)?.name, id,
                        source = packageName,
                    )
                    Incoming(latest, style.messages, style.user.key, chat)
                }
            }
        } catch (_: RuntimeException) {
            null
        }
    }

    /** The one Reply button of [notification], only when the chat app itself made it. */
    fun replyAction(packageName: String, notification: Notification): ReplyAction? {
        return try {
            val action = notification.actions.orEmpty().singleOrNull {
                it?.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY
            } ?: return null
            val target = action.actionIntent ?: return null
            if (target.creatorPackage != packageName) return null
            val input = action.remoteInputs.orEmpty().singleOrNull { it?.allowFreeFormInput == true } ?: return null
            if (input.resultKey.isNullOrBlank() || input.resultKey.length > MAX_EVENT_KEY) return null
            ReplyAction(target, input)
        } catch (_: RuntimeException) {
            // An unusable external action cannot safely receive a reply.
            null
        }
    }

    /** Sends one text through the reply action. False when the chat app withdrew the action. */
    fun handOver(context: Context, action: ReplyAction, text: String): Boolean {
        try {
            val intent = Intent()
            val results = Bundle().apply { putCharSequence(action.input.resultKey, text) }
            RemoteInput.addResultsToIntent(arrayOf(action.input), intent, results)
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            action.target.send(context, 0, intent)
            return true
        } catch (_: PendingIntent.CanceledException) {
            // WhatsApp withdrew the action before the reply could be sent.
        } catch (_: SecurityException) {
            // The notification action is no longer available to this listener.
        } catch (_: IllegalArgumentException) {
            // A malformed remote input cannot receive a reply.
        }
        return false
    }

    class ReplyAction(val target: PendingIntent, val input: RemoteInput)

    private fun CharSequence?.exceedsNameLimit(): Boolean = this != null && length > Rule.MAX_NAME_ENTRY

    /** Marks a notification posted by the debug fake chat. */
    const val FAKE_CHAT_EXTRA = "com.wareply.app.FAKE_CHAT"
    const val MAX_EVENT_KEY = 512
    private const val MAX_NOTIFICATION_MESSAGES = 25
}
