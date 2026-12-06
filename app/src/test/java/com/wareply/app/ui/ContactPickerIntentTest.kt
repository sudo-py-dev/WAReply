package com.wareply.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContactPickerIntentTest {
    private val picker = File("src/main/java/com/wareply/app/ui/ContactPicker.kt").readText()

    @Test fun `the picker intent names the phone contact type and no data uri`() {
        assertTrue(picker.contains("Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)"))
        assertFalse(picker.contains("ACTION_PICK, ContactsContract"))
    }

    @Test fun `the picker needs no contacts permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("READ_CONTACTS"))
    }
}
