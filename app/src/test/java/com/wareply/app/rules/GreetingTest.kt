package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class GreetingTest {
    @Test fun `english greetings follow the hour`() {
        assertEquals("Good morning", Greeting.forHour(5, Locale.ENGLISH))
        assertEquals("Good morning", Greeting.forHour(11, Locale.ENGLISH))
        assertEquals("Good afternoon", Greeting.forHour(12, Locale.ENGLISH))
        assertEquals("Good afternoon", Greeting.forHour(17, Locale.ENGLISH))
        assertEquals("Good evening", Greeting.forHour(18, Locale.ENGLISH))
        assertEquals("Good evening", Greeting.forHour(2, Locale.ENGLISH))
    }

    @Test fun `hebrew and arabic have their own`() {
        assertEquals("בוקר טוב", Greeting.forHour(8, Locale.forLanguageTag("he")))
        assertEquals("ערב טוב", Greeting.forHour(20, Locale.forLanguageTag("iw")))
        assertEquals("صباح الخير", Greeting.forHour(8, Locale.forLanguageTag("ar")))
        assertEquals("مساء الخير", Greeting.forHour(15, Locale.forLanguageTag("ar")))
    }

    @Test fun `other languages fall back to english`() {
        assertEquals("Good morning", Greeting.forHour(9, Locale.FRENCH))
    }

    @Test fun `the placeholder fills in a reply`() {
        val chat = Conversation(group = false, title = null, sender = "Dana", number = null)
        val at = java.time.LocalDateTime.of(2026, 1, 5, 9, 30)
        assertEquals("Good morning Dana", ReplyBuilder.fill("{greeting} {name}", chat, "hi", at, Locale.ENGLISH))
    }
}
