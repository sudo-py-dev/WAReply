package com.wareply.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTest {
    private fun parse(action: String?, token: String?, expected: String = "abc", allowed: Boolean = true) =
        Automation.parse(action, token, expected, allowed)

    @Test fun `each action maps to its command`() {
        assertEquals(Command.ENABLE, parse(Automation.ACTION_ENABLE, "abc"))
        assertEquals(Command.DISABLE, parse(Automation.ACTION_DISABLE, "abc"))
        assertEquals(Command.TOGGLE, parse(Automation.ACTION_TOGGLE, "abc"))
    }

    @Test fun `ignored while the feature is off`() {
        assertNull(parse(Automation.ACTION_ENABLE, "abc", allowed = false))
    }

    @Test fun `missing or wrong token is ignored`() {
        assertNull(parse(Automation.ACTION_ENABLE, null))
        assertNull(parse(Automation.ACTION_ENABLE, ""))
        assertNull(parse(Automation.ACTION_ENABLE, "abd"))
        assertNull(parse(Automation.ACTION_ENABLE, "ABC"))
        assertNull(parse(Automation.ACTION_ENABLE, "abc "))
        assertNull(parse(Automation.ACTION_ENABLE, "ab"))
    }

    @Test fun `empty expected token never matches, even an empty one`() {
        assertNull(parse(Automation.ACTION_ENABLE, "", expected = ""))
        assertNull(parse(Automation.ACTION_ENABLE, " ", expected = " "))
    }

    @Test fun `unknown or missing action is ignored`() {
        assertNull(parse(null, "abc"))
        assertNull(parse("android.intent.action.BOOT_COMPLETED", "abc"))
        assertNull(parse("com.wareply.app.action.enable", "abc"))
    }

    @Test fun `apply gives the new state`() {
        assertTrue(Automation.apply(false, Command.ENABLE))
        assertTrue(Automation.apply(true, Command.ENABLE))
        assertFalse(Automation.apply(true, Command.DISABLE))
        assertFalse(Automation.apply(false, Command.DISABLE))
        assertTrue(Automation.apply(false, Command.TOGGLE))
        assertFalse(Automation.apply(true, Command.TOGGLE))
    }

    @Test fun `token is lowercase hex of fixed length`() {
        val token = Automation.tokenFrom(ByteArray(16) { (it * 17).toByte() })
        assertEquals(32, token.length)
        assertTrue(token.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals("00", Automation.tokenFrom(byteArrayOf(0)))
        assertEquals("ff", Automation.tokenFrom(byteArrayOf(-1)))
    }

    @Test fun `no event when no app is chosen`() {
        assertNull(Automation.replied(EventTarget.OFF, "Away", false, 1L))
    }

    @Test fun `event goes to the chosen app only and carries no chat details`() {
        val tasker = Automation.replied(EventTarget.TASKER, "Away", true, 42L)!!
        assertEquals("net.dinglisch.android.taskerm", tasker.packageName)
        assertEquals("com.arlosoft.macrodroid", Automation.replied(EventTarget.MACRODROID, "Away", true, 42L)!!.packageName)
        assertEquals(Automation.EVENT_REPLIED, tasker.action)
        assertEquals("Away", tasker.rule)
        assertEquals(true, tasker.group)
        assertEquals(42L, tasker.timeMillis)
    }

    @Test fun `a long rule name is cut`() {
        assertEquals(60, (Automation.replied(EventTarget.TASKER, "r".repeat(200), false, 1L)!!.rule).length)
    }

    @Test fun tokensOfOtherLengthsAndOddTextAreRejected() {
        val long = "a".repeat(100_000)
        assertNull(parse(Automation.ACTION_ENABLE, long))
        assertNull(parse(Automation.ACTION_ENABLE, ""))
        assertNull(parse(Automation.ACTION_ENABLE, "ab"))
        assertNull(parse(Automation.ACTION_ENABLE, "abc\u0000"))
        assertNull(parse(Automation.ACTION_ENABLE, "abc", expected = " "))
        assertEquals(Command.TOGGLE, parse(Automation.ACTION_TOGGLE, long, expected = long))
        assertEquals(Command.ENABLE, parse(Automation.ACTION_ENABLE, "t\u00f6ken\ud83d\ude00", expected = "t\u00f6ken\ud83d\ude00"))
    }
}
