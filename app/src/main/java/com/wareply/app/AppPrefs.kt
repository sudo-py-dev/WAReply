// App-wide preferences that are not part of the rules: update checks and the debug fake chat.
package com.wareply.app

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.edit

class AppPrefs(context: Context) {
    private val preferences = context.getSharedPreferences("app", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() {
            val saved = preferences.getString(THEME_MODE, null)
            return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
        }
        set(value) = preferences.edit { putString(THEME_MODE, value.name) }

    internal var legacyLanguage: String
        get() = preferences.getString(LANGUAGE, "").orEmpty()
        set(value) = preferences.edit { putString(LANGUAGE, value) }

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
        get() = BuildConfig.FAKE_CHAT && (BuildConfig.ISOLATED_FAKE_CHAT || preferences.getBoolean(FAKE_ONLY, true))
        @SuppressLint("UseKtx") set(value) = preferences.edit().putBoolean(FAKE_ONLY, value).apply()

    /** Lets Tasker, MacroDroid and similar apps switch auto-reply on or off. Off by default. */
    var automationOn: Boolean
        get() = preferences.getBoolean(AUTOMATION_ON, false)
        @SuppressLint("UseKtx") set(value) = preferences.edit().putBoolean(AUTOMATION_ON, value).apply()

    /** The secret a broadcast must carry. Created on first use and never empty. */
    var automationToken: String
        get() = preferences.getString(AUTOMATION_TOKEN, null)?.takeIf { it.isNotBlank() } ?: newToken()
        @SuppressLint("UseKtx") set(value) = preferences.edit().putString(AUTOMATION_TOKEN, value).apply()

    fun newToken(): String {
        val bytes = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return com.wareply.app.automation.Automation.tokenFrom(bytes).also { automationToken = it }
    }

    private companion object {
        const val THEME_MODE = "theme_mode"
        const val LANGUAGE = "language"
        const val AUTOMATION_ON = "automation_on"
        const val AUTOMATION_TOKEN = "automation_token"

        const val AUTO_UPDATE = "auto_update"
        const val LAST_CHECK = "last_update_check"
        const val FAKE_ONLY = "fake_chat_only"
    }
}

enum class ThemeMode(val label: Int) {
    SYSTEM(R.string.follow_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}
