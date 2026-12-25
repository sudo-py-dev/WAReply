package com.wareply.app.ui.home

import com.wareply.app.rules.Backup
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.FakePreferences
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyBuilder
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSettings
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.TriggerKind
import com.wareply.app.rules.Verdict
import com.wareply.app.rules.select
import com.wareply.app.web.AiDraft
import com.wareply.app.web.DraftAnswer
import com.wareply.app.web.DraftChecks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

class AiMenuActivationTest {
    @Test fun `a generated nested menu routes repeated numbers after saving and returning to the root`() {
        val answer = """
            {"app":"WAReply","version":2,"rules":[
              {"id":"root","trigger":"help","matchType":"EXACT","replies":["1. משלוחים\n2. איסוף"]},
              {"id":"shipping","parentId":" ROOT ","trigger":"1","matchType":"EXACT","replies":["1. מקומי\n0. תפריט ראשי"]},
              {"id":"pickup","parentId":"root","trigger":"2","matchType":"EXACT","replies":["[כתובת]"]},
              {"id":"local","parentId":"Shipping","trigger":"1","matchType":"EXACT","replies":["[מחיר]"],"goTo":"SHIPPING"},
              {"id":"return","parentId":"shipping","trigger":"0","matchType":"EXACT","replies":["1. משלוחים\n2. איסוף"],"goTo":"Root"}
            ]}
        """.trimIndent()
        val draft = (DraftAnswer.read(answer, 0) as AiDraft.Result.Ready).rules
        val ids = (1..draft.size).map { "saved-$it" }.iterator()
        val merged = Backup.merge(emptyList(), draft, ids::next)!!
        val store = RuleStore(FakePreferences())
        val saved = store.saveRules(merged.map { it.copy(enabled = true) })!!.rules
        val chat = Conversation(group = false, title = null, sender = "Synthetic chat", number = null)
        val date = LocalDateTime.of(2026, 12, 10, 12, 0)
        val history = HistoryStore(FakePreferences())
        var now = 1_000_000L
        fun send(text: String): String? {
            now += 5_000
            val rule = RuleEngine.select(saved, chat, text, date, now, history) ?: return null
            history.record(rule.id, chat.key, now)
            return rule.id
        }
        assertNull(send("1"))
        assertEquals("saved-1", send("help"))
        assertEquals("saved-2", send("1"))
        assertNull(send("2"))
        assertEquals("saved-4", send("1"))
        assertEquals("saved-5", send("0"))
        assertEquals("saved-3", send("2"))
    }

    @Test fun `a saved AI menu answers only choices explicitly switched on in that chat and time window`() {
        val menuText = "1. מלאי\n2. איסוף\n3. משלוחים"
        val modelAnswer = Backup.export(
            listOf(
                Rule(id = "away", kind = TriggerKind.ANY, replies = listOf("Away")),
                Rule(id = "menu", trigger = "help", only = listOf("Demo chat"), replies = listOf(menuText)),
                menuChoice("hours", "1", "Open [opening hours]."),
                menuChoice("location", "2", "Visit [address]."),
                menuChoice("contact", "3", "Contact [email]."),
                menuChoice("back", "0", menuText),
            ),
        )
        val draft = (DraftAnswer.read(modelAnswer, 0) as AiDraft.Result.Ready).rules
        assertTrue(DraftChecks.badMenuOptions(draft).isEmpty())
        val replacements = listOf("new-away", "new-menu", "new-hours", "new-location", "new-contact", "new-back").iterator()
        val saved = RuleSettings(Backup.merge(emptyList(), draft, replacements::next)!!)
        assertTrue(saved.rules.none { it.enabled })
        val preferences = FakePreferences()
        val store = RuleStore(preferences)
        val menuOn = store.saveRules(withRuleEnabled(saved, "new-menu", true).rules)!!
        assertFalse(menuOn.enabled)
        assertEquals(listOf("new-menu"), menuOn.rules.filter { it.enabled }.map { it.id })

        val chat = Conversation(group = false, title = null, sender = "Demo chat", number = null)
        val other = chat.copy(sender = "Other chat")
        val date = LocalDateTime.of(2026, 12, 10, 12, 0)
        val history = HistoryStore(FakePreferences())
        val now = 1_000_000L
        fun select(settings: RuleSettings, text: String, at: Long = now + 5_000, who: Conversation = chat): Rule? =
            RuleEngine.select(settings.rules, who, text, date, at, history)

        assertNull(select(menuOn, "help", who = other))
        val menu = select(menuOn, "help", now)!!
        assertEquals("new-menu", menu.id)
        assertEquals(listOf(menuText), ReplyBuilder.plan(menu, chat, "help", date, Locale.ENGLISH, Random(0)).texts)
        history.record(menu.id, chat.key, now)
        assertNull(select(menuOn, "1"))
        assertEquals(
            Verdict.DISABLED,
            RuleEngine.explain(menuOn.rules, chat, "1", date, now + 5_000, history)
                .first { (rule, _) -> rule.id == "new-hours" }.second,
        )

        assertTrue(store.saveRules(withRuleEnabled(menuOn, "new-hours", true).rules) != null)
        val hoursOn = RuleStore(preferences).read()
        assertFalse(hoursOn.enabled)
        assertEquals(listOf("new-menu", "new-hours"), hoursOn.rules.filter { it.enabled }.map { it.id })
        assertNull(select(hoursOn, "2"))
        assertNull(select(hoursOn, "1 please"))
        assertNull(select(hoursOn, "1", who = other))
        assertNull(select(hoursOn, "1", at = now + 10 * 60_000L))
        val hours = select(hoursOn, " 1 ")!!
        assertEquals("new-hours", hours.id)
        assertEquals(listOf("Open [opening hours]."), ReplyBuilder.plan(hours, chat, "1", date, Locale.ENGLISH, Random(0)).texts)
        history.record(hours.id, chat.key, now + 5_000)

        val backOn = store.saveRules(withRuleEnabled(hoursOn, "new-back", true).rules)!!
        val back = select(backOn, "0", now + 10_000)!!
        assertEquals("new-back", back.id)
        assertEquals(listOf(menuText), ReplyBuilder.plan(back, chat, "0", date, Locale.ENGLISH, Random(0)).texts)
        history.record(back.id, chat.key, now + 10_000)
        assertNull(select(backOn, "מלאי", now + 15_000))
        assertEquals(hours.id, select(backOn, "1", now + 15_000)?.id)
        val hoursOff = store.saveRules(withRuleEnabled(backOn, "new-hours", false).rules)!!
        assertNull(select(hoursOff, "1", now + 15_000))
    }

    private fun menuChoice(id: String, answer: String, reply: String): Rule =
        Rule(id = id, parentId = "menu", goTo = "menu", trigger = answer, matchType = MatchType.EXACT, replies = listOf(reply))
}
