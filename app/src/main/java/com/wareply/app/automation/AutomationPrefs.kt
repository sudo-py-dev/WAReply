// Whether other apps may switch replies on or off, their secret code, and who hears about sent replies.
package com.wareply.app.automation

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.wareply.app.appPreferences
import java.security.SecureRandom

class AutomationPrefs internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.appPreferences())

    /** Lets Tasker, MacroDroid and similar apps switch auto-reply on or off. Off by default. */
    var automationOn: Boolean
        get() = preferences.getBoolean(AUTOMATION_ON, false)
        set(value) = preferences.edit { putBoolean(AUTOMATION_ON, value) }

    /** The secret a broadcast must carry. Created on first use and never empty. */
    var automationToken: String
        get() = preferences.getString(AUTOMATION_TOKEN, null)?.takeIf { it.isNotBlank() } ?: newToken()
        private set(value) = preferences.edit { putString(AUTOMATION_TOKEN, value) }

    /** The app that gets a broadcast after each sent reply. Off by default. */
    var automationEvents: EventTarget
        get() = EventTarget.entries.firstOrNull { it.name == preferences.getString(AUTOMATION_EVENTS, null) } ?: EventTarget.OFF
        set(value) = preferences.edit { putString(AUTOMATION_EVENTS, value.name) }

    fun newToken(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Automation.tokenFrom(bytes).also { automationToken = it }
    }

    private companion object {
        const val AUTOMATION_ON = "automation_on"
        const val AUTOMATION_TOKEN = "automation_token"
        const val AUTOMATION_EVENTS = "automation_events"
    }
}
