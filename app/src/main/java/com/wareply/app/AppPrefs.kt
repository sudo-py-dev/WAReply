// App-wide preferences that are not part of the rules: update checks and the debug fake chat.
package com.wareply.app

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.edit
import com.wareply.app.automation.EventTarget
import com.wareply.app.rules.NeverReply
import com.wareply.app.secret.KeystoreKey
import com.wareply.app.secret.SecretBox
import com.wareply.app.web.AiKeyBinding
import com.wareply.app.web.AiReply
import com.wareply.app.web.ModelListCache
import com.wareply.app.web.WebReply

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

        @SuppressLint("UseKtx")
        set(value) = preferences.edit().putBoolean(AUTO_UPDATE, value).apply()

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

        @SuppressLint("UseKtx")
        set(value) = preferences.edit().putLong(LAST_CHECK, value).apply()

    /**
     * Debug builds answer only the fake chat while this is on, so a test never replies to a real
     * person. Release builds always answer WhatsApp and ignore this setting.
     */
    var fakeChatOnly: Boolean
        get() = BuildConfig.FAKE_CHAT && (BuildConfig.ISOLATED_FAKE_CHAT || preferences.getBoolean(FAKE_ONLY, true))

        @SuppressLint("UseKtx")
        set(value) = preferences.edit().putBoolean(FAKE_ONLY, value).apply()

    /** Lets Tasker, MacroDroid and similar apps switch auto-reply on or off. Off by default. */
    var automationOn: Boolean
        get() = preferences.getBoolean(AUTOMATION_ON, false)

        @SuppressLint("UseKtx")
        set(value) = preferences.edit().putBoolean(AUTOMATION_ON, value).apply()

    /** The secret a broadcast must carry. Created on first use and never empty. */
    var automationToken: String
        get() = preferences.getString(AUTOMATION_TOKEN, null)?.takeIf { it.isNotBlank() } ?: newToken()

        @SuppressLint("UseKtx")
        private set(value) = preferences.edit().putString(AUTOMATION_TOKEN, value).apply()

    /** The app that gets a broadcast after each sent reply. Off by default. */
    var automationEvents: EventTarget
        get() = EventTarget.entries.firstOrNull { it.name == preferences.getString(AUTOMATION_EVENTS, null) } ?: EventTarget.OFF
        set(value) = preferences.edit { putString(AUTOMATION_EVENTS, value.name) }

    /** What a new rule starts with. See RuleDefaults. */
    var ruleDefaults: com.wareply.app.rules.Rule
        get() = com.wareply.app.rules.RuleDefaults.decode(preferences.getString(RULE_DEFAULTS, null))
        set(value) = preferences.edit { putString(RULE_DEFAULTS, com.wareply.app.rules.RuleDefaults.encode(value)) }

    /** A message that switches replies off for the chat it comes from. Empty means off. */
    var optOutWord: String
        get() = preferences.getString(OPT_OUT_WORD, "").orEmpty()
        set(value) = preferences.edit { putString(OPT_OUT_WORD, value.trim().take(com.wareply.app.rules.OptOuts.MAX_WORD)) }

    /** A message that switches replies back on for the chat it comes from. */
    var optInWord: String
        get() = preferences.getString(OPT_IN_WORD, "").orEmpty()
        set(value) = preferences.edit { putString(OPT_IN_WORD, value.trim().take(com.wareply.app.rules.OptOuts.MAX_WORD)) }

    /** Chats that switched replies off. Kept on this phone only. */
    var optedOutChats: String
        get() = preferences.getString(OPTED_OUT, "").orEmpty()
        set(value) = preferences.edit { putString(OPTED_OUT, value.take(com.wareply.app.rules.OptOuts.MAX_STORED)) }

    /** The opted-out chats, read fresh each time so a change made on the settings page is seen by the next notification. */
    fun optedOut(): com.wareply.app.rules.OptOuts = com.wareply.app.rules.OptOuts.decode(optedOutChats)

    /** Reads, changes and saves the opted-out chats in one step, so the listener and the settings page cannot overwrite each other. */
    fun <T> updateOptedOut(change: (com.wareply.app.rules.OptOuts) -> T): T = synchronized(OPT_OUT_LOCK) {
        val chats = optedOut()
        val result = change(chats)
        optedOutChats = chats.encoded()
        result
    }

    /**
     * When this phone first ran a version that keys chats by id, in epoch milliseconds. Set once, on first use, and never
     * changed: opt-outs made before it may be copied to a chat's id for a short while (see ChatIdMigration).
     */
    fun idsSince(now: Long = System.currentTimeMillis()): Long = synchronized(OPT_OUT_LOCK) {
        preferences.getLong(IDS_SINCE, 0L).takeIf { it > 0L } ?: now.also { preferences.edit(commit = true) { putLong(IDS_SINCE, it) } }
    }

    /** The pause between replies in one chat and the most replies per minute. Always within range. */
    var loopLimits: com.wareply.app.rules.LoopLimits
        get() = com.wareply.app.rules.LoopLimits.of(
            preferences.getInt(LOOP_COOLDOWN, com.wareply.app.rules.LoopLimits.DEFAULT.cooldownSeconds),
            preferences.getInt(LOOP_PER_MINUTE, com.wareply.app.rules.LoopLimits.DEFAULT.perMinute),
        )
        set(value) {
            val safe = com.wareply.app.rules.LoopLimits.of(value.cooldownSeconds, value.perMinute)
            preferences.edit {
                putInt(LOOP_COOLDOWN, safe.cooldownSeconds)
                putInt(LOOP_PER_MINUTE, safe.perMinute)
            }
        }

    /** Which chat apps get replies: WhatsApp, WhatsApp Business, renamed clones. All on by default. */
    var chatSources: com.wareply.app.service.ChatPackages.Sources
        get() = com.wareply.app.service.ChatPackages.Sources.decode(preferences.getString(CHAT_SOURCES, null))
        set(value) = preferences.edit { putString(CHAT_SOURCES, value.encode()) }

    /** Messages that fit one of these entries never get a reply. See NeverReply. */
    var neverReply: List<String>
        get() = preferences.getString(NEVER_REPLY_ENTRIES, null)?.let(NeverReply::decode)
            ?: NeverReply.parse(preferences.getString(NEVER_REPLY, "").orEmpty())
        set(value) = preferences.edit { putString(NEVER_REPLY_ENTRIES, NeverReply.encode(value)) }

    /** The faint doodle pattern behind the rule list. Off by default. */
    var doodle: Boolean
        get() = preferences.getBoolean(DOODLE, false)
        set(value) = preferences.edit { putBoolean(DOODLE, value) }

    /** Show a notification for each delayed reply, with Send now and Cancel. Off by default. */
    var pendingNotifications: Boolean
        get() = preferences.getBoolean(PENDING_NOTIFICATIONS, false)
        set(value) = preferences.edit { putBoolean(PENDING_NOTIFICATIONS, value) }

    /** The user's own https address that gets a copy of each sent reply. Empty means off. Github build only. */
    var logUrl: String
        get() = preferences.getString(LOG_URL, "").orEmpty()
        set(value) = preferences.edit { putString(LOG_URL, value.trim().take(WebReply.MAX_URL)) }

    /**
     * The user's own AI provider key. It is sealed with a Keystore key before it is stored, and is
     * never backed up or logged. A key saved by an older version is sealed the first time it is
     * read. When the Keystore is unusable the key is not stored at all, never stored in the clear.
     */
    internal data class AiConfig(val endpoint: String, val key: String, val model: String)

    internal fun aiConfig(): AiConfig = synchronized(aiLock) {
        AiConfig(aiEndpoint, aiKey, aiModel)
    }

    val aiKey: String
        get() = synchronized(aiLock) {
            val key = KeystoreKey.get()
            val sealed = preferences.getString(AI_KEY_SEALED, null)
            val plain = if (sealed != null) {
                key?.let { SecretBox.open(it, sealed) }.orEmpty()
            } else {
                val legacy = preferences.getString(AI_KEY, null) ?: return@synchronized ""
                val moved = key?.let { SecretBox.seal(it, legacy) }
                preferences.edit {
                    remove(AI_KEY)
                    if (moved != null) putString(AI_KEY_SEALED, moved)
                }
                if (moved != null) legacy else ""
            }
            if (plain.isEmpty()) return@synchronized ""
            // A key saved before keys were bound to a host belongs to the address in use now.
            val bound = preferences.getString(AI_KEY_HOST, null)
                ?: AiKeyBinding.hostOf(aiEndpoint).also { preferences.edit { putString(AI_KEY_HOST, it) } }
            if (AiKeyBinding.usable(bound, aiEndpoint)) plain else ""
        }

    /** Whether the key was cleared or could be sealed and saved. Never stores the key in the clear. */
    internal fun saveAiKey(value: String): Boolean = synchronized(aiLock) {
        val plain = value.trim().take(AiReply.MAX_KEY)
        val sealed = if (plain.isEmpty()) null else KeystoreKey.get()?.let { SecretBox.seal(it, plain) }
        preferences.edit {
            remove(AI_KEY)
            if (sealed == null) {
                remove(AI_KEY_SEALED)
                remove(AI_KEY_HOST)
            } else {
                putString(AI_KEY_SEALED, sealed)
                putString(AI_KEY_HOST, AiKeyBinding.originKey(aiEndpoint))
            }
        }
        plain.isEmpty() || sealed != null
    }

    /** Remembers the model list each provider address and key answered, so the settings page shows it at once. */
    internal val aiModelsCache: ModelListCache
        get() = ModelListCache(
            clock = { System.currentTimeMillis() },
            load = { preferences.getString(it, null) },
            store = { name, value -> preferences.edit { putString(name, value) } },
        )

    var aiModel: String
        get() = preferences.getString(AI_MODEL, null)?.takeIf { it.isNotBlank() } ?: AiReply.DEFAULT_MODEL
        set(value) = synchronized(aiLock) {
            preferences.edit { putString(AI_MODEL, value.trim().take(AiReply.MAX_MODEL)) }
        }

    var aiEndpoint: String
        get() = preferences.getString(AI_ENDPOINT, null)?.takeIf { it.isNotBlank() } ?: AiReply.DEFAULT_ENDPOINT
        set(value) = synchronized(aiLock) {
            val next = value.trim().take(WebReply.MAX_URL)
            // The key was entered for one host. Another host never receives it.
            val drop = AiKeyBinding.dropsKey(aiEndpoint, next)
            preferences.edit {
                putString(AI_ENDPOINT, next)
                if (drop) {
                    remove(AI_KEY)
                    remove(AI_KEY_SEALED)
                    remove(AI_KEY_HOST)
                }
            }
        }

    /**
     * The user's Dialogflow service account (client email, private key, project). Sealed with the
     * Keystore key like the AI key, never backed up or logged, and not stored at all when the Keystore
     * is unusable. Setting null removes it.
     */
    internal var dialogflowAccount: com.wareply.app.web.Dialogflow.Account?
        get() = synchronized(dialogflowLock) {
            val sealed = preferences.getString(DIALOGFLOW_SEALED, null) ?: return@synchronized null
            val plain = KeystoreKey.get()?.let { SecretBox.open(it, sealed) } ?: return@synchronized null
            com.wareply.app.web.Dialogflow.parseAccount(plain)
        }
        set(value) = synchronized(dialogflowLock) {
            val sealed = value?.let { KeystoreKey.get()?.let { key -> SecretBox.seal(key, com.wareply.app.web.Dialogflow.encode(value)) } }
            preferences.edit { if (sealed == null) remove(DIALOGFLOW_SEALED) else putString(DIALOGFLOW_SEALED, sealed) }
            com.wareply.app.web.DialogflowClient.forget()
        }

    /** The language code Dialogflow gets with each question, such as "en" or "he". */
    var dialogflowLanguage: String
        get() = preferences.getString(DIALOGFLOW_LANGUAGE, null)?.takeIf(com.wareply.app.web.Dialogflow::validLanguage)
            ?: com.wareply.app.web.Dialogflow.DEFAULT_LANGUAGE
        set(value) = preferences.edit { putString(DIALOGFLOW_LANGUAGE, value.trim()) }

    internal fun dialogflowConfig(): com.wareply.app.web.DialogflowConfig? =
        dialogflowAccount?.let { com.wareply.app.web.DialogflowConfig(it, dialogflowLanguage) }

    fun newToken(): String {
        val bytes = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return com.wareply.app.automation.Automation.tokenFrom(bytes).also { automationToken = it }
    }

    private companion object {
        val aiLock = Any()
        val dialogflowLock = Any()
        const val DIALOGFLOW_SEALED = "dialogflow_account_sealed"
        const val DIALOGFLOW_LANGUAGE = "dialogflow_language"
        const val THEME_MODE = "theme_mode"
        const val LANGUAGE = "language"
        const val AI_KEY_HOST = "ai_key_host"
        const val RULE_DEFAULTS = "rule_defaults"
        const val OPT_OUT_WORD = "opt_out_word"
        const val OPT_IN_WORD = "opt_in_word"
        const val OPTED_OUT = "opted_out_chats"
        val OPT_OUT_LOCK = Any()
        const val IDS_SINCE = "chat_ids_since"
        const val NEVER_REPLY = "never_reply"
        const val NEVER_REPLY_ENTRIES = "never_reply_entries"
        const val CHAT_SOURCES = "chat_sources"
        const val LOOP_COOLDOWN = "loop_cooldown_seconds"
        const val LOOP_PER_MINUTE = "loop_per_minute"
        const val PENDING_NOTIFICATIONS = "pending_notifications"
        const val DOODLE = "doodle"
        const val LOG_URL = "log_url"
        const val AI_KEY = "ai_key"
        const val AI_KEY_SEALED = "ai_key_sealed"
        const val AI_MODEL = "ai_model"
        const val AI_ENDPOINT = "ai_endpoint"
        const val AUTOMATION_ON = "automation_on"
        const val AUTOMATION_TOKEN = "automation_token"
        const val AUTOMATION_EVENTS = "automation_events"

        const val AUTO_UPDATE = "auto_update"
        const val AUTO_DOWNLOAD_UPDATES = "auto_download_updates"
        const val UPDATE_AUTO_ATTEMPTED = "update_auto_attempted"
        const val LAST_CHECK = "last_update_check"
        const val UPDATE_PROMPTED = "update_prompted"
        const val FAKE_ONLY = "fake_chat_only"
    }
}

/** [label] is short: the three options sit side by side in Settings. */
enum class ThemeMode(val label: Int) {
    SYSTEM(R.string.theme_auto),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}
