package com.wareply.app.rules

import com.wareply.app.ui.editor.ListOverridesSenders
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenderListTest {
    private fun direct(sender: String?, number: String? = null) = Conversation(group = false, title = null, sender = sender, number = number)

    private fun rule(contacts: ContactFilter, only: List<String> = emptyList()) =
        Rule(id = "r", trigger = "hi", replies = listOf("yes"), contacts = contacts, only = only)

    @Test fun `a saved name is a saved contact`() {
        assertTrue(RuleEngine.isSavedContact(direct("Dana Levi")))
        assertTrue(RuleEngine.isSavedContact(direct("  Dana  ")))
    }

    @Test fun `a number is not a saved contact`() {
        assertFalse(RuleEngine.isSavedContact(direct("+972 54-123-4567")))
        assertFalse(RuleEngine.isSavedContact(direct("")))
        assertFalse(RuleEngine.isSavedContact(direct(null)))
    }

    @Test fun `a name with a leading tilde is not a saved contact`() {
        assertFalse(RuleEngine.isSavedContact(direct("~Dana")))
        assertFalse(RuleEngine.isSavedContact(direct("  ~ Dana")))
        assertFalse(RuleEngine.isSavedContact(direct("~+972 54-123-4567")))
    }

    @Test fun `the saved filter skips a tilde sender and the unknown filter takes it`() {
        val chat = direct("~Dana")
        assertFalse(RuleEngine.appliesTo(rule(ContactFilter.SAVED), chat))
        assertTrue(RuleEngine.appliesTo(rule(ContactFilter.UNKNOWN), chat))
    }

    @Test fun `with a list the sender setting is not used`() {
        val chat = direct(null, number = "+972541234567")
        assertFalse(RuleEngine.isSavedContact(chat))
        assertTrue(RuleEngine.appliesTo(rule(ContactFilter.SAVED, only = listOf("+972 54-123-4567")), chat))
        assertFalse(RuleEngine.appliesTo(rule(ContactFilter.SAVED, only = listOf("Someone")), chat))
    }

    @Test fun `the editor warns only when a list and a sender setting both exist`() {
        assertTrue(ListOverridesSenders.applies(rule(ContactFilter.SAVED, only = listOf("Dana"))))
        assertFalse(ListOverridesSenders.applies(rule(ContactFilter.EVERYONE, only = listOf("Dana"))))
        assertFalse(ListOverridesSenders.applies(rule(ContactFilter.SAVED)))
    }
}
