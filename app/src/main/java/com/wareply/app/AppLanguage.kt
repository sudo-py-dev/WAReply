// Uses Android's per-app language preference, with a local fallback on older devices.
package com.wareply.app

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

enum class AppLanguage(val tag: String, val label: Int) {
    SYSTEM("", R.string.follow_system),
    ENGLISH("en", R.string.language_english),
    HEBREW("he", R.string.language_hebrew),
    ARABIC("ar", R.string.language_arabic),
    ;

    companion object {
        fun current(context: Context): AppLanguage {
            val tag = if (Build.VERSION.SDK_INT >= 33) {
                context.getSystemService(LocaleManager::class.java).applicationLocales[0]?.language.orEmpty()
            } else {
                AppPrefs(context).legacyLanguage
            }
            val normalized = if (tag == "iw") "he" else tag
            return entries.firstOrNull { it.tag == normalized } ?: SYSTEM
        }
    }

    fun apply(context: Context) {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            AppPrefs(context).legacyLanguage = tag
        }
    }
}

internal fun Context.withAppLanguage(): Context {
    if (Build.VERSION.SDK_INT >= 33) return this
    val language = AppLanguage.current(this)
    if (language == AppLanguage.SYSTEM) return this
    val locale = Locale.forLanguageTag(language.tag)
    val configuration = Configuration(resources.configuration).apply { setLocale(locale) }
    return createConfigurationContext(configuration)
}

internal fun Context.migrateAppLanguage() {
    if (Build.VERSION.SDK_INT < 33) return
    val prefs = AppPrefs(this)
    if (prefs.legacyLanguage.isEmpty()) return
    if (AppLanguage.current(this) == AppLanguage.SYSTEM) {
        AppLanguage.entries.firstOrNull { it.tag == prefs.legacyLanguage }?.apply(this)
    }
    prefs.legacyLanguage = ""
}
