// App-wide reply settings the listener follows: which chats, how often, opt-outs and alerts.
package com.wareply.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.wareply.app.BuildConfig
import com.wareply.app.appPreferences
import com.wareply.app.rules.LoopLimits
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.OptOutStore
import com.wareply.app.rules.OptOuts
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleDefaults

class ReplyPrefs internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.appPreferences())

    /**
     * Debug builds answer only the fake chat while this is on, so a test never replies to a real
     * person. Release builds always answer WhatsApp and ignore this setting.
     */
    var fakeChatOnly: Boolean
        get() = BuildConfig.FAKE_CHAT && (BuildConfig.ISOLATED_FAKE_CHAT || preferences.getBoolean(FAKE_ONLY, true))
        set(value) = preferences.edit { putBoolean(FAKE_ONLY, value) }

    /** What a new rule starts with. See RuleDefaults. */
    var ruleDefaults: Rule
        get() = RuleDefaults.decode(preferences.getString(RULE_DEFAULTS, null))
        set(value) = preferences.edit { putString(RULE_DEFAULTS, RuleDefaults.encode(value)) }

    /** A message that switches replies off for the chat it comes from. Empty means off. */
    var optOutWord: String
        get() = preferences.getString(OPT_OUT_WORD, "").orEmpty()
        set(value) = preferences.edit { putString(OPT_OUT_WORD, value.trim().take(OptOuts.MAX_WORD)) }

    /** A message that switches replies back on for the chat it comes from. */
    var optInWord: String
        get() = preferences.getString(OPT_IN_WORD, "").orEmpty()
        set(value) = preferences.edit { putString(OPT_IN_WORD, value.trim().take(OptOuts.MAX_WORD)) }

    internal val optOuts = OptOutStore(preferences)

    fun optedOut(): OptOuts = optOuts.read()

    fun <T> updateOptedOut(change: (OptOuts) -> T): T = optOuts.update(change)

    /** The pause between replies in one chat and the most replies per minute. Always within range. */
    var loopLimits: LoopLimits
        get() = LoopLimits.of(
            preferences.getInt(LOOP_COOLDOWN, LoopLimits.DEFAULT.cooldownSeconds),
            preferences.getInt(LOOP_PER_MINUTE, LoopLimits.DEFAULT.perMinute),
        )
        set(value) {
            val safe = LoopLimits.of(value.cooldownSeconds, value.perMinute)
            preferences.edit {
                putInt(LOOP_COOLDOWN, safe.cooldownSeconds)
                putInt(LOOP_PER_MINUTE, safe.perMinute)
            }
        }

    /** Which chat apps get replies: WhatsApp, WhatsApp Business, renamed clones. All on by default. */
    var chatSources: ChatPackages.Sources
        get() = ChatPackages.Sources.decode(preferences.getString(CHAT_SOURCES, null))
        set(value) = preferences.edit { putString(CHAT_SOURCES, value.encode()) }

    /** Messages that fit one of these entries never get a reply. See NeverReply. */
    var neverReply: List<String>
        get() = preferences.getString(NEVER_REPLY_ENTRIES, null)?.let(NeverReply::decode)
            ?: NeverReply.parse(preferences.getString(NEVER_REPLY, "").orEmpty())
        set(value) = preferences.edit { putString(NEVER_REPLY_ENTRIES, NeverReply.encode(value)) }

    /** Show a notification for each delayed reply, with Send now and Cancel. Off by default. */
    var pendingNotifications: Boolean
        get() = preferences.getBoolean(PENDING_NOTIFICATIONS, false)
        set(value) = preferences.edit { putBoolean(PENDING_NOTIFICATIONS, value) }

    /** The user's own https address that gets a copy of each sent reply. Empty means off. Github build only. */
    var logUrl: String
        get() = preferences.getString(LOG_URL, "").orEmpty()
        set(value) = preferences.edit { putString(LOG_URL, value.trim().take(Rule.MAX_URL)) }

    private companion object {
        const val FAKE_ONLY = "fake_chat_only"
        const val RULE_DEFAULTS = "rule_defaults"
        const val OPT_OUT_WORD = "opt_out_word"
        const val OPT_IN_WORD = "opt_in_word"
        const val LOOP_COOLDOWN = "loop_cooldown_seconds"
        const val LOOP_PER_MINUTE = "loop_per_minute"
        const val CHAT_SOURCES = "chat_sources"
        const val NEVER_REPLY = "never_reply"
        const val NEVER_REPLY_ENTRIES = "never_reply_entries"
        const val PENDING_NOTIFICATIONS = "pending_notifications"
        const val LOG_URL = "log_url"
    }
}
