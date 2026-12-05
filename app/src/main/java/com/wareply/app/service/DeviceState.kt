// Reads the phone states a rule can require: locked, charging, silent, Do Not Disturb and car mode.
package com.wareply.app.service

import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.os.BatteryManager
import android.os.PowerManager
import com.wareply.app.rules.PhoneState

object DeviceState {
    /** The states that hold right now. Reading them needs no permission; anything unreadable counts as not holding. */
    fun read(context: Context): Set<PhoneState> = buildSet {
        try {
            val power = context.getSystemService(PowerManager::class.java)
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            if (power?.isInteractive == false || keyguard?.isKeyguardLocked == true) add(PhoneState.LOCKED)
            if (context.getSystemService(BatteryManager::class.java)?.isCharging == true) add(PhoneState.CHARGING)
            val ringer = context.getSystemService(AudioManager::class.java)?.ringerMode
            if (ringer == AudioManager.RINGER_MODE_SILENT || ringer == AudioManager.RINGER_MODE_VIBRATE) add(PhoneState.SILENT)
            val filter = context.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
            if (filter != null && filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            ) {
                add(PhoneState.DO_NOT_DISTURB)
            }
            if (context.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_CAR) {
                add(PhoneState.CAR_MODE)
            }
        } catch (_: RuntimeException) {
            // A vendor service that throws leaves the remaining states unknown, which means not holding.
        }
    }
}
