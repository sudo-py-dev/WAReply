// App-wide preferences that are not part of the rules: update checks and the debug fake chat.
package com.wareply.app

import android.annotation.SuppressLint
import android.content.Context

class AppPrefs(context: Context) {
    private val preferences = context.getSharedPreferences("app", Context.MODE_PRIVATE)

    /** Check GitHub for a newer version when the app opens (github flavor only). */
    var autoUpdate: Boolean
        get() = preferences.getBoolean(AUTO_UPDATE, true)
        @SuppressLint("UseKtx") set(value) = preferences.edit().putBoolean(AUTO_UPDATE, value).apply()

    var lastUpdateCheck: Long
        get() = preferences.getLong(LAST_CHECK, 0L)
        @SuppressLint("UseKtx") set(value) = preferences.edit().putLong(LAST_CHECK, value).apply()

    /**
     * Debug builds answer only the fake chat while this is on, so a test never replies to a real
     * person. Release builds always answer WhatsApp and ignore this setting.
     */
    var fakeChatOnly: Boolean
        get() = BuildConfig.FAKE_CHAT && preferences.getBoolean(FAKE_ONLY, true)
        @SuppressLint("UseKtx") set(value) = preferences.edit().putBoolean(FAKE_ONLY, value).apply()

    private companion object {
        const val AUTO_UPDATE = "auto_update"
        const val LAST_CHECK = "last_update_check"
        const val FAKE_ONLY = "fake_chat_only"
    }
}
