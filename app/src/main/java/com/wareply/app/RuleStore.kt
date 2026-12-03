// Stores only the user-authored settings in private app storage.
package com.wareply.app

import android.annotation.SuppressLint
import android.content.Context

internal data class RuleSettings(
    val pattern: String = "",
    val reply: String = "",
    val enabled: Boolean = false,
)

internal class RuleStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_rule", Context.MODE_PRIVATE)

    fun read() = RuleSettings(
        pattern = preferences.getString("pattern", "").orEmpty(),
        reply = preferences.getString("reply", "").orEmpty(),
        enabled = preferences.getBoolean("enabled", false),
    )

    // The KTX helper discards the commit result needed to show a save failure.
    @SuppressLint("UseKtx")
    fun save(settings: RuleSettings): Boolean =
        preferences.edit()
            .putString("pattern", settings.pattern)
            .putString("reply", settings.reply)
            .putBoolean("enabled", settings.enabled)
            .commit()
}
