// What the user chose about updates, and what the updater already did.
package com.wareply.app.update

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.wareply.app.appPreferences

class UpdatePrefs internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.appPreferences())

    /** Check GitHub for a newer version when the app opens (github flavor only). */
    var autoUpdate: Boolean
        get() = preferences.getBoolean(AUTO_UPDATE, true)
        set(value) = preferences.edit { putBoolean(AUTO_UPDATE, value) }

    /** Download and open the Android installer in the foreground, only after opt-in. */
    var autoDownloadUpdates: Boolean
        get() = preferences.getBoolean(AUTO_DOWNLOAD_UPDATES, false)
        set(value) = preferences.edit { putBoolean(AUTO_DOWNLOAD_UPDATES, value) }

    /** Avoid repeating an automatic attempt if Android's install prompt is declined. */
    var updateAutoAttempted: String
        get() = preferences.getString(UPDATE_AUTO_ATTEMPTED, "").orEmpty()
        set(value) = preferences.edit { putString(UPDATE_AUTO_ATTEMPTED, value) }

    /** The newest version the update dialog already opened for, so it opens once per version. */
    var updatePrompted: String
        get() = preferences.getString(UPDATE_PROMPTED, "").orEmpty()
        set(value) = preferences.edit { putString(UPDATE_PROMPTED, value) }

    var lastUpdateCheck: Long
        get() = preferences.getLong(LAST_CHECK, 0L)
        set(value) = preferences.edit { putLong(LAST_CHECK, value) }

    private companion object {
        const val AUTO_UPDATE = "auto_update"
        const val AUTO_DOWNLOAD_UPDATES = "auto_download_updates"
        const val UPDATE_AUTO_ATTEMPTED = "update_auto_attempted"
        const val UPDATE_PROMPTED = "update_prompted"
        const val LAST_CHECK = "last_update_check"
    }
}
