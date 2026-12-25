package com.wareply.app.ui.components

import com.wareply.app.ui.editor.ReplyEdit
import com.wareply.app.ui.editor.ReplyText
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyMarkupTest {
    private fun spans(text: String) = ReplyMarkup.parse(text).spans.map { Triple(it.start, it.end, it.format) }

    @Test fun `each mark is removed and styled`() {
        val m = ReplyMarkup.parse("a *bold* _it_ ~gone~ ```code``` z")
        assertEquals("a bold it gone code z", m.text)
        assertEquals(
            listOf(Format.BOLD, Format.ITALIC, Format.STRIKE, Format.MONO),
            m.spans.map { it.format },
        )
        assertEquals("bold", m.text.substring(m.spans[0].start, m.spans[0].end))
        assertEquals("code", m.text.substring(m.spans[3].start, m.spans[3].end))
    }

    @Test fun `what the editor inserts is read back`() {
        Format.entries.forEach { format ->
            val edit = ReplyText.wrap(ReplyEdit("hello world", 6, 11), format)!!
            val m = ReplyMarkup.parse(edit.text)
            assertEquals("hello world", m.text)
            assertEquals(listOf(Triple(6, 11, format)), spans(edit.text))
        }
    }

    @Test fun `marks nest`() {
        val m = ReplyMarkup.parse("*bold _and italic_*")
        assertEquals("bold and italic", m.text)
        assertEquals(setOf(Format.BOLD, Format.ITALIC), m.spans.map { it.format }.toSet())
    }

    @Test fun `plain look-alikes stay as written`() {
        listOf("**", "~", "_ _", "``` ```x", "5*5=25 and 3*3=9").forEach { assertEquals(it, ReplyMarkup.parse(it).text) }
        assertEquals("2 * 3 * 4", ReplyMarkup.parse("2 * 3 * 4").text)
        assertEquals("snake_case_name", ReplyMarkup.parse("snake_case_name").text)
        assertEquals("*unclosed", ReplyMarkup.parse("*unclosed").text)
        assertEquals(emptyList<MarkSpan>(), ReplyMarkup.parse("a*b and c*d").spans)
    }

    @Test fun `a mark does not run across lines`() {
        assertEquals("*a\nb*", ReplyMarkup.parse("*a\nb*").text)
    }

    @Test fun `mono keeps marks inside as text`() {
        assertEquals("*x*", ReplyMarkup.parse("```*x*```").text)
    }

    @Test fun `odd input never throws and stays bounded`() {
        listOf("", "*", "**", "***", "```", "``````", "~~~~", "_*~_*~", "*".repeat(5000), "_a".repeat(3000)).forEach {
            val m = ReplyMarkup.parse(it)
            assertEquals(true, m.text.length <= 4000)
            m.spans.forEach { s -> assertEquals(true, s.start in 0..s.end && s.end <= m.text.length) }
        }
    }

    @Test fun `emoji and right to left text pass through`() {
        assertEquals("שלום 👋 עולם", ReplyMarkup.parse("*שלום* 👋 _עולם_").text)
    }
}
