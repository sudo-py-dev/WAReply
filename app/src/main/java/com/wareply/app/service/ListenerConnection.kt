// Whether Android connected the notification listener, and how to ask for the connection again.
package com.wareply.app.service

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object ListenerConnection {
    private val connectionState = MutableStateFlow(false)
    val connection = connectionState.asStateFlow()

    fun accessGranted(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            ?.isNotificationListenerAccessGranted(ComponentName(context, ReplyListener::class.java)) == true

    fun requestConnection(context: Context) {
        if (connection.value || !accessGranted(context)) return
        try {
            NotificationListenerService.requestRebind(ComponentName(context, ReplyListener::class.java))
        } catch (error: RuntimeException) {
            Log.w(TAG, "Listener rebind failed: ${error.javaClass.simpleName}")
        }
    }

    /**
     * Some phones keep notification access granted after an update or a force stop but never
     * reconnect the listener, so no reply is ever sent. Turning the component off and on makes
     * Android bind it again. Reserve the component reset for a deliberate retry in the UI.
     */
    fun reconnect(context: Context) {
        if (connection.value || !accessGranted(context)) return
        val component = ComponentName(context, ReplyListener::class.java)
        val packages = context.packageManager
        try {
            try {
                packages.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            } finally {
                packages.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
            }
            requestConnection(context)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Listener reconnect failed: ${error.javaClass.simpleName}")
        }
    }

    internal fun changed(connected: Boolean) {
        connectionState.value = connected
    }

    private const val TAG = "WAReply"
}
