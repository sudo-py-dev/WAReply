// The priority notification a rule can raise each time it answers, such as when someone asks for a person.
package com.wareply.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wareply.app.MainActivity
import com.wareply.app.R

object RuleAlerts {
    private const val CHANNEL = "rule_alerts"

    /** Ids below the waiting-reply notifications, rotating so a burst of alerts stays readable. */
    private const val FIRST_ID = 5_000
    private const val ID_COUNT = 50
    private var next = 0

    /** Shows that [ruleLabel] answered [chatLabel]. Quietly does nothing when notifications are off. */
    fun show(context: Context, ruleLabel: String, chatLabel: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.rule_alert_channel), NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_wareply_glyph)
            .setContentTitle(context.getString(R.string.rule_alert_title, ruleLabel))
            .setContentText(context.getString(R.string.rule_alert_text, chatLabel))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        val id = synchronized(this) { FIRST_ID + next.also { next = (next + 1) % ID_COUNT } }
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // The permission was taken back between the check and the call.
        }
    }
}
