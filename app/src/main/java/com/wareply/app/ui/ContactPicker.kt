// Picks one phone contact with the system picker. Android grants access to that single contact
// only, so WAReply never needs the contacts permission and never sees the rest of the address book.
package com.wareply.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.wareply.app.rules.ChatEntry
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The system's phone-number picker; returns the picked row, or null when cancelled. The intent names only the phone
 * contact type, with no data URI, so only apps that pick contacts can answer it and no file picker is offered.
 */
private class PickPhone : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) =
        Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

/** Opens the system contact picker; [onPicked] gets the entry, or null when the contact could not be read. */
@Composable
fun rememberContactPicker(onPicked: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onResult by rememberUpdatedState(onPicked)
    val picker = rememberLauncherForActivityResult(PickPhone()) { uri ->
        if (uri != null) {
            scope.launch {
                val contact = withContext(Dispatchers.IO) { readContact(context, uri) }
                onResult(contact)
            }
        }
    }
    return {
        try {
            picker.launch(Unit)
        } catch (_: ActivityNotFoundException) {
            onResult(null)
        }
    }
}

private fun readContact(context: Context, uri: Uri): String? = try {
    context.contentResolver.query(
        uri,
        arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
        null,
        null,
        null,
    )?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        ChatEntry.compose(cursor.getString(0), cursor.getString(1))
    }
} catch (_: SecurityException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

/** The list entry for a picked contact: its trimmed name, else an international number. */
fun contactEntry(name: String?, number: String?): String? =
    name?.trim()?.takeIf { it.isNotEmpty() && it.length <= Rule.MAX_NAME_ENTRY }
        ?: number?.let(RuleEngine::phoneNumber)
