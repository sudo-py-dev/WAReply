// The user's Dialogflow account, sealed, and the language it is asked in.
package com.wareply.app.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.wareply.app.appPreferences
import com.wareply.app.secret.KeystoreKey
import com.wareply.app.secret.SecretBox

class DialogflowPrefs internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.appPreferences())

    /**
     * The user's Dialogflow service account (client email, private key, project). Sealed with the
     * Keystore key like the AI key, never backed up or logged, and not stored at all when the Keystore
     * is unusable. Setting null removes it.
     */
    internal var dialogflowAccount: Dialogflow.Account?
        get() = synchronized(dialogflowLock) {
            val sealed = preferences.getString(DIALOGFLOW_SEALED, null) ?: return@synchronized null
            val plain = KeystoreKey.get()?.let { SecretBox.open(it, sealed) } ?: return@synchronized null
            Dialogflow.parseAccount(plain)
        }
        set(value) = synchronized(dialogflowLock) {
            val sealed = value?.let { KeystoreKey.get()?.let { key -> SecretBox.seal(key, Dialogflow.encode(value)) } }
            preferences.edit { if (sealed == null) remove(DIALOGFLOW_SEALED) else putString(DIALOGFLOW_SEALED, sealed) }
            DialogflowClient.forget()
        }

    /** The language code Dialogflow gets with each question, such as "en" or "he". */
    var dialogflowLanguage: String
        get() = preferences.getString(DIALOGFLOW_LANGUAGE, null)?.takeIf(Dialogflow::validLanguage)
            ?: Dialogflow.DEFAULT_LANGUAGE
        set(value) = preferences.edit { putString(DIALOGFLOW_LANGUAGE, value.trim()) }

    internal fun dialogflowConfig(): DialogflowConfig? =
        dialogflowAccount?.let { DialogflowConfig(it, dialogflowLanguage) }

    private companion object {
        val dialogflowLock = Any()
        const val DIALOGFLOW_SEALED = "dialogflow_account_sealed"
        const val DIALOGFLOW_LANGUAGE = "dialogflow_language"
    }
}
