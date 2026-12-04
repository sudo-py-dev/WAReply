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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The system's phone-number picker; returns the picked row, or null when cancelled. */
private class PickPhone : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

/**
 * A button that adds a contact to a list. WhatsApp shows saved contacts by the name saved on the
 * phone, so the name is what gets added; a contact without a name falls back to its number.
 * [onPicked] gets null when the contact could not be read.
 */
@Composable
fun ContactPickerButton(enabled: Boolean, onPicked: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(PickPhone()) { uri ->
        if (uri != null) scope.launch { onPicked(withContext(Dispatchers.IO) { readContact(context, uri) }) }
    }
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        onClick = {
            try {
                picker.launch(Unit)
            } catch (_: ActivityNotFoundException) {
                onPicked(null)
            }
        },
        enabled = enabled,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        Icon(Icons.Outlined.Contacts, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Text(stringResource(R.string.choose_contact), Modifier.padding(start = ButtonDefaults.IconSpacing))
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
        contactEntry(cursor.getString(0), cursor.getString(1))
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
