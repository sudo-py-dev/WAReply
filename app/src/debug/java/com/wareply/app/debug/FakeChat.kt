// Debug builds only: a fake chat that posts WhatsApp-style message notifications with a reply
// button, so the whole reply path can be tested without real messages. Replies land back in the
// same notification and in logcat (tag WAReplyFakeChat).
package com.wareply.app.debug

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.rules.ChatMatcher
import com.wareply.app.rules.Rule
import com.wareply.app.service.ChatNotifications

object FakeChat {
    private const val CHANNEL = "fake_chat"
    private const val KEY_REPLY = "reply"
    private const val EXTRA_CHAT = "chat"
    private const val TAG = "WAReplyFakeChat"
    private const val MAX_MESSAGES = 12
    private const val MAX_CHATS = 64

    private data class Line(val text: String, val from: String?, val number: String?, val at: Long)

    /** Each chat's recent lines, so the notification shows the conversation like WhatsApp does. */
    private val chats = linkedMapOf<String, MutableList<Line>>()

    /** Posts a message from [sender]; [group] makes it a group chat with that title. */
    fun receive(context: Context, sender: String, text: String, group: String? = null, number: String? = null) {
        val name = sender.take(Rule.MAX_NAME_ENTRY)
        val title = group?.take(Rule.MAX_NAME_ENTRY)
        val phone = number?.let(ChatMatcher::phoneNumber)
        val key = title?.let { "g:$it" } ?: "d:${phone ?: name}"
        // Keep one extra character so the real listener can reject an oversized notification.
        val body = text.take(Rule.MAX_MESSAGE + 1)
        if (BuildConfig.ISOLATED_FAKE_CHAT) Log.i(TAG, "posted length for $key: ${body.length}")
        append(key, Line(body, name, phone, System.currentTimeMillis()))
        post(context, key, title)
    }

    /** Called when WAReply answered through the reply button. */
    fun replied(context: Context, key: String, text: String) {
        Log.i(TAG, "reply in $key: $text")
        append(key, Line(text, null, null, System.currentTimeMillis()))
        post(context, key, key.removePrefix("g:").takeIf { key.startsWith("g:") })
    }

    private fun append(key: String, line: Line) = synchronized(chats) {
        if (!chats.containsKey(key) && chats.size >= MAX_CHATS) chats.remove(chats.keys.first())
        val lines = chats.getOrPut(key) { mutableListOf() }
        lines += line
        while (lines.size > MAX_MESSAGES) lines.removeAt(0)
    }

    private fun post(context: Context, key: String, group: String?) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "notification permission missing")
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        val importance = if (BuildConfig.ISOLATED_FAKE_CHAT) {
            NotificationManager.IMPORTANCE_LOW
        } else {
            NotificationManager.IMPORTANCE_DEFAULT
        }
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Fake chat (debug)", importance))

        val me = Person.Builder().setName("You").build()
        val style = NotificationCompat.MessagingStyle(me).setGroupConversation(group != null).setConversationTitle(group)
        synchronized(chats) { chats[key].orEmpty().toList() }.forEach { line ->
            val person = line.from?.let { name ->
                Person.Builder().setName(name).apply { line.number?.let { setUri("tel:$it") } }.build()
            }
            style.addMessage(line.text, line.at, person)
        }

        val id = key.hashCode()
        val reply = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, FakeReplyReceiver::class.java).putExtra(EXTRA_CHAT, key),
            // Mutable: the system writes the typed reply into this intent.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val action = NotificationCompat.Action.Builder(R.drawable.ic_wareply, "Reply", reply)
            .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel("Reply").build())
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_wareply)
            .setStyle(style)
            .addAction(action)
            .addExtras(Bundle().apply { putBoolean(ChatNotifications.FAKE_CHAT_EXTRA, true) })
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    internal fun chatOf(intent: Intent): String? = intent.getStringExtra(EXTRA_CHAT)

    internal fun replyOf(intent: Intent): String? =
        RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString()
}

/** `adb shell am broadcast -a com.wareply.app.debug.FAKE_MESSAGE --es sender Dana --es text hi` */
class FakeChatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sender = intent.getStringExtra("sender")?.takeIf { it.isNotBlank() } ?: "Test contact"
        val text = intent.getStringExtra("text")?.takeIf { it.isNotBlank() } ?: return
        FakeChat.receive(context, sender, text, intent.getStringExtra("group"), intent.getStringExtra("number"))
    }
}

/** Receives what WAReply typed into the fake chat's reply button. */
class FakeReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = FakeChat.chatOf(intent) ?: return
        val text = FakeChat.replyOf(intent) ?: return
        FakeChat.replied(context, key, text)
    }
}
