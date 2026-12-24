// How the app looks: theme, language and background. Other settings live beside the feature they belong to.
package com.wareply.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class AppPrefs internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.appPreferences())

    var themeMode: ThemeMode
        get() {
            val saved = preferences.getString(THEME_MODE, null)
            return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
        }
        set(value) = preferences.edit { putString(THEME_MODE, value.name) }

    internal var legacyLanguage: String
        get() = preferences.getString(LANGUAGE, "").orEmpty()
        set(value) = preferences.edit { putString(LANGUAGE, value) }

    /** The faint doodle pattern behind the rule list. Off by default. */
    var doodle: Boolean
        get() = preferences.getBoolean(DOODLE, false)
        set(value) = preferences.edit { putBoolean(DOODLE, value) }

    private companion object {
        const val THEME_MODE = "theme_mode"
        const val LANGUAGE = "language"
        const val DOODLE = "doodle"
    }
}

/** [label] is short: the three options sit side by side in Settings. */
enum class ThemeMode(val label: Int) {
    SYSTEM(R.string.theme_auto),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

/** The one file every settings class shares, so moving a setting between classes never moves saved data. */
internal fun Context.appPreferences(): SharedPreferences = getSharedPreferences("app", Context.MODE_PRIVATE)
