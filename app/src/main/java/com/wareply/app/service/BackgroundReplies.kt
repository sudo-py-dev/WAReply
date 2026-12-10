// Keeps the notification listener's process at foreground priority while automatic replies are on.
package com.wareply.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.wareply.app.MainActivity
import com.wareply.app.R
import com.wareply.app.rules.RuleStore
import com.wareply.app.withAppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The visible background service is optional. It never gates replies from the Android-bound listener. */
internal fun keepRepliesInForeground(automationOn: Boolean, listenerAccess: Boolean, statusAlertAllowed: Boolean): Boolean =
    automationOn && listenerAccess && statusAlertAllowed

class BackgroundReplies : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store by lazy { RuleStore(this) }
    private var eligibilityCheck: Job? = null
    private var watching = false
    private val notificationSettings = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            checkStillAllowed()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ReplyListener.accessGranted(this) || !alertsAvailable(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (!watching) {
            try {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    statusNotification(),
                    if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
                )
            } catch (error: RuntimeException) {
                Log.w(TAG, "Foreground service could not start: ${error.javaClass.simpleName}")
                stopSelf(startId)
                return START_NOT_STICKY
            }
            watching = true
            store.addChangeListener(::checkStillAllowed)
            val filter = IntentFilter().apply {
                addAction(NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED)
                addAction(NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(this, notificationSettings, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            scope.launch {
                ReplyListener.connection.collectLatest { connected ->
                    if (!connected) {
                        checkStillAllowed()
                        // Let Android recover a transient disconnect first. A connection cancels the retry.
                        delay(1_500)
                        ReplyListener.requestConnection(this@BackgroundReplies)
                    }
                }
            }
        }
        checkStillAllowed()
        // Android may restart an already running foreground service after ordinary process pressure.
        // Every restart rechecks the saved switch and access before continuing.
        return START_STICKY
    }

    private fun checkStillAllowed() {
        eligibilityCheck?.cancel()
        eligibilityCheck = scope.launch {
            val enabled = withContext(Dispatchers.IO) { store.read().enabled }
            if (!keepRepliesInForeground(enabled, ReplyListener.accessGranted(this@BackgroundReplies), alertsAvailable(this@BackgroundReplies))) {
                stopSelf()
            }
        }
    }

    private fun statusNotification(): Notification {
        val localized = withAppLanguage()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, localized.getString(R.string.background_replies_title), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_wareply)
            .setContentTitle(localized.getString(R.string.background_replies_title))
            .setContentText(localized.getString(R.string.background_replies_notification))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        if (watching) {
            store.removeChangeListener()
            unregisterReceiver(notificationSettings)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "WAReply"
        private const val CHANNEL = "background_replies"
        private const val NOTIFICATION_ID = 42

        fun alertsAvailable(context: Context): Boolean {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return false
            return manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
        }

        /** Only a visible activity starts a new foreground service. Android handles sticky restarts. */
        fun startFromActivity(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, BackgroundReplies::class.java))
            } catch (error: RuntimeException) {
                Log.w(TAG, "Background replies could not start: ${error.javaClass.simpleName}")
            }
        }

        fun openAlertSettings(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channelBlocked = manager?.areNotificationsEnabled() == true &&
                manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
            val intent = Intent(if (channelBlocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (channelBlocked) intent.putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                try {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null)))
                } catch (_: ActivityNotFoundException) {
                    // Some Android variants hide app settings.
                }
            }
        }
    }
}

/** Android normally rebinds on boot and app updates; this also asks once on devices that don't. */
class ReplyListenerRecovery : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ReplyListener.requestConnection(context)
        }
    }
}
