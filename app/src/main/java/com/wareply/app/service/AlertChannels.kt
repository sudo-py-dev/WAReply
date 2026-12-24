// Whether Android lets one of WAReply's notification channels show, and the settings page that changes it.
package com.wareply.app.service

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

internal fun channelAvailable(context: Context, channel: String): Boolean {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    return manager.areNotificationsEnabled() && manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
}

/** Opens the channel's page when only the channel is blocked, otherwise the app's. [flags] are added to the intent. */
internal fun openChannelSettings(context: Context, channel: String, flags: Int = 0) {
    val manager = context.getSystemService(NotificationManager::class.java)
    val channelBlocked = manager?.areNotificationsEnabled() == true &&
        manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE
    val intent = Intent(if (channelBlocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(flags)
    if (channelBlocked) intent.putExtra(Settings.EXTRA_CHANNEL_ID, channel)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null)).addFlags(flags),
            )
        } catch (_: ActivityNotFoundException) {
            // Some Android variants hide app settings.
        }
    }
}
