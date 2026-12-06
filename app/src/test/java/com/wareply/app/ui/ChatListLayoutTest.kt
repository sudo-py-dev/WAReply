package com.wareply.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChatListLayoutTest {
    private val conditions = File("src/main/java/com/wareply/app/ui/ConditionScreens.kt").readText()
    private val components = File("src/main/java/com/wareply/app/ui/Components.kt").readText()

    @Test fun `the contacts icon sits in the field and the extra button is gone`() {
        val list = conditions.substringAfter("private fun ChatList(").substringBefore("private fun ChatEntryRow")
        assertTrue(list.contains("Icons.Outlined.Contacts"))
        assertTrue(list.contains("trailingIcon"))
        assertFalse(Regex("TextButton\\([^)]*pick").containsMatchIn(list))
    }

    @Test fun `the skip list waits behind an add-an-exception link`() {
        assertTrue(conditions.contains("R.string.add_exception"))
        assertTrue(conditions.contains("showSkip || rule.ignore.isNotEmpty()"))
    }

    @Test fun `the more link is part of the hint line`() {
        val hint = components.substringAfter("fun HintRow(").substringBefore("/** Exactly one choice")
        assertTrue(hint.contains("R.string.hint_more"))
        assertFalse(hint.contains("InfoButton"))
    }
}
