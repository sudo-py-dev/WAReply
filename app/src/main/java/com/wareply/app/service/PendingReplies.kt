// Replies that wait for their delay, so the user can send one now or cancel it from a notification,
// and so a rule can cancel the other replies still waiting for the same chat.
package com.wareply.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wareply.app.AppPrefs
import com.wareply.app.R

object PendingReplies {
    private const val CHANNEL = "pending_replies"
    private const val ACTION_SEND_NOW = "com.wareply.app.action.SEND_NOW"
    private const val ACTION_CANCEL = "com.wareply.app.action.CANCEL_REPLY"
    private const val EXTRA_ID = "id"
    private const val MAX_PREVIEW = 120

    /** Notification ids start here so they never clash with other notifications of the app. */
    private const val FIRST_ID = 10_000

    private class Entry(val chatKey: String, val handler: Handler, val token: Any, val run: Runnable, val onDrop: () -> Unit)

    private val entries = LinkedHashMap<Int, Entry>()
    private var nextId = FIRST_ID

    fun alertsAvailable(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun openAlertSettings(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channelBlocked = manager?.areNotificationsEnabled() == true &&
            manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        val intent = Intent(if (channelBlocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (channelBlocked) intent.putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(android.net.Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: ActivityNotFoundException) {
                // Some Android variants hide app settings.
            }
        }
    }

    /**
     * Sends [send] after [delayMillis] on [handler]. While it waits, a notification can send it now
     * or cancel it, when the user turned that on.
     */
    fun schedule(
        context: Context,
        handler: Handler,
        token: Any,
        chatKey: String,
        chatLabel: String,
        preview: String,
        delayMillis: Long,
        onDrop: () -> Unit = {},
        send: () -> Unit,
    ) {
        if (delayMillis <= 0L) {
            if (!handler.postAtTime({ send() }, token, android.os.SystemClock.uptimeMillis())) onDrop()
            return
        }
        val app = context.applicationContext
        val id: Int
        val runnable: Runnable
        synchronized(entries) {
            id = nextId
            nextId = if (nextId == Int.MAX_VALUE) FIRST_ID else nextId + 1
            runnable = Runnable {
                if (take(id) != null) {
                    dismiss(app, id)
                    send()
                }
            }
            entries[id] = Entry(chatKey, handler, token, runnable, onDrop)
        }
        if (!handler.postDelayed(runnable, token, delayMillis)) {
            take(id)?.onDrop?.invoke()
            return
        }
        StayAwake.forAtLeast(app, delayMillis)
        if (AppPrefs(app).pendingNotifications) {
            show(app, id, chatLabel, preview, delayMillis)
            // A cancel or clear that ran before the notification was published could not remove it.
            if (synchronized(entries) { id !in entries }) dismiss(app, id)
        }
    }

    /** Drops every reply still waiting for [chatKey]. */
    fun cancelChat(context: Context, chatKey: String) {
        val dropped = synchronized(entries) {
            entries.filterValues { it.chatKey == chatKey }.keys.toList().mapNotNull { id -> take(id)?.let { id to it } }
        }
        dropped.forEach { (id, entry) ->
            entry.handler.removeCallbacks(entry.run, entry.token)
            entry.onDrop()
            dismiss(context.applicationContext, id)
        }
    }

    /** Forgets every waiting reply, for example when Android disconnects the listener. */
    fun clear(context: Context, handler: Handler) {
        val dropped = synchronized(entries) {
            entries.filterValues { it.handler === handler }.keys.mapNotNull { id -> take(id)?.let { id to it } }
        }
        dropped.forEach { (id, entry) ->
            entry.handler.removeCallbacks(entry.run, entry.token)
            entry.onDrop()
            dismiss(context.applicationContext, id)
        }
        StayAwake.release()
    }

    internal fun cancel(context: Context, id: Int) {
        take(id)?.let {
            it.handler.removeCallbacks(it.run, it.token)
            it.onDrop()
        }
        dismiss(context.applicationContext, id)
    }

    internal fun sendNow(context: Context, id: Int) {
        val entry = synchronized(entries) { entries[id] } ?: return dismiss(context.applicationContext, id)
        entry.handler.removeCallbacks(entry.run, entry.token)
        if (!entry.handler.postAtTime(entry.run, entry.token, android.os.SystemClock.uptimeMillis())) {
            take(id)?.onDrop?.invoke()
            dismiss(context.applicationContext, id)
        }
    }

    private fun take(id: Int): Entry? = synchronized(entries) { entries.remove(id) }

    private fun show(context: Context, id: Int, chatLabel: String, preview: String, delayMillis: Long) {
        if (!alertsAvailable(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.pending_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val seconds = ((delayMillis + 999) / 1000).toInt()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_wareply)
            .setContentTitle(context.getString(R.string.pending_title, chatLabel))
            .setContentText(preview.take(MAX_PREVIEW))
            .setSubText(context.getString(R.string.pending_in, context.resources.getQuantityString(R.plurals.seconds, seconds, seconds)))
            .setWhen(System.currentTimeMillis() + delayMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setTimeoutAfter(delayMillis + 5_000L)
            .addAction(0, context.getString(R.string.pending_send_now), action(context, ACTION_SEND_NOW, id))
            .addAction(0, context.getString(R.string.pending_cancel), action(context, ACTION_CANCEL, id))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // The permission was taken back between the check and the call.
        }
    }

    private fun dismiss(context: Context, id: Int) {
        NotificationManagerCompat.from(context).cancel(id)
    }

    private fun action(context: Context, name: String, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id * 2 + if (name == ACTION_CANCEL) 1 else 0,
            Intent(context, Receiver::class.java).setAction(name).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Not exported: only the notification's own buttons reach it. */
    class Receiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getIntExtra(EXTRA_ID, -1)
            if (id < FIRST_ID) return
            when (intent.action) {
                ACTION_SEND_NOW -> sendNow(context, id)
                ACTION_CANCEL -> cancel(context, id)
            }
        }
    }
}
