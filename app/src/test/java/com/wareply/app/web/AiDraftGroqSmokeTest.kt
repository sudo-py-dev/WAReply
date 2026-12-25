package com.wareply.app.web

import com.wareply.app.rules.Backup
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.FakePreferences
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.ReplyBuilder
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.select
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

/** Opt-in contract tests. Use a local GROQ_API_KEY and send synthetic descriptions only. */
class AiDraftGroqSmokeTest {
    @Test fun `the menu starter asks for missing facts before drafting`() {
        val key = System.getenv("GROQ_API_KEY").orEmpty()
        assumeTrue("set WAREPLY_LIVE_GROQ=1 and GROQ_API_KEY", System.getenv("WAREPLY_LIVE_GROQ") == "1" && key.isNotBlank())
        val endpoint = AiProvider.GROQ.endpoint
        val statuses = mutableListOf<Int?>()
        val description = "When someone writes “menu” or “info”, send a menu: 1 for opening hours, 2 for the address, 3 for prices. " +
            "Answer each number with the details, and let them go back to the menu."
        val outcome = AiDraft.generate("openai/gpt-oss-120b", description, endpoint, 0) { body ->
            WebClient.probeRaw(endpoint, key, body).also { statuses += it.code }
        }
        assertTrue("HTTP statuses $statuses; outcome ${(outcome as? AiDraft.Outcome.Failed)?.failure}", outcome is AiDraft.Outcome.Question)
        val question = (outcome as AiDraft.Outcome.Question).text
        assertTrue("Question: $question", question.contains("price", ignoreCase = true))
    }

    @Test fun `missing hours prompt a question and the answer produces a draft`() {
        val key = System.getenv("GROQ_API_KEY").orEmpty()
        assumeTrue("set WAREPLY_LIVE_GROQ=1 and GROQ_API_KEY", System.getenv("WAREPLY_LIVE_GROQ") == "1" && key.isNotBlank())
        val endpoint = AiProvider.GROQ.endpoint
        val statuses = mutableListOf<Int?>()
        val description = "When someone asks for our opening hours, reply with our actual hours."
        val answer = "Monday to Friday, 09:00-17:00."
        val first = AiDraft.generate("openai/gpt-oss-120b", description, endpoint, 0) { body ->
            WebClient.probeRaw(endpoint, key, body).also { statuses += it.code }
        }
        assertTrue("HTTP statuses $statuses; outcome ${(first as? AiDraft.Outcome.Failed)?.failure}", first is AiDraft.Outcome.Question)
        val question = (first as AiDraft.Outcome.Question).text
        assertTrue(question.contains("hour", ignoreCase = true) || question.contains("open", ignoreCase = true))

        val history = listOf(AiDraft.Exchange(description, question))
        val draft = AiDraft.generate("openai/gpt-oss-120b", answer, endpoint, 0, history = history) { body ->
            WebClient.probeRaw(endpoint, key, body).also { statuses += it.code }
        }
        assertTrue("HTTP statuses $statuses; outcome ${(draft as? AiDraft.Outcome.Failed)?.failure}", draft is AiDraft.Outcome.Ready)
        val rules = (draft as AiDraft.Outcome.Ready).rules
        assertTrue(rules.none { it.enabled })
        assertTrue(DraftChecks.reviewIsValid(rules))
        assertTrue(rules.flatMap { it.replies }.any { "09:00" in it && "17:00" in it })
    }

    private fun generate(description: String, style: AiDraft.Style = AiDraft.Style()): List<Rule> {
        val key = System.getenv("GROQ_API_KEY").orEmpty()
        assumeTrue("set WAREPLY_LIVE_GROQ=1 and GROQ_API_KEY", System.getenv("WAREPLY_LIVE_GROQ") == "1" && key.isNotBlank())
        val endpoint = AiProvider.GROQ.endpoint
        val statuses = mutableListOf<Int?>()
        val outcome = AiDraft.generate("openai/gpt-oss-120b", description, endpoint, 0, style) { body ->
            WebClient.probeRaw(endpoint, key, body).also { statuses += it.code }
        }
        assertTrue("HTTP statuses $statuses; outcome ${(outcome as? AiDraft.Outcome.Failed)?.failure}", outcome is AiDraft.Outcome.Ready)
        val draft = (outcome as AiDraft.Outcome.Ready).rules
        assertTrue(draft.none { it.enabled })
        assertTrue(DraftChecks.reviewIsValid(draft))
        val saved = Backup.merge(emptyList(), draft)!!
        val store = RuleStore(FakePreferences())
        return store.saveRules(saved.map { it.copy(enabled = true) })!!.rules
    }

    @Test fun `three levels reuse numbers locally and can return to root`() {
        val rules = generate(
            "In direct chats only, exact help opens 1 Orders, 2 Hours. Hours reply 09:00-17:00. " +
                "Orders opens 1 Delivery, 2 Returns, 0 Main menu. Delivery opens 1 Local, 2 International, 0 Main menu. " +
                "Local replies 'Local delivery details pending.' International replies 'International delivery details pending.' " +
                "Returns replies 'Return details pending.' No other shortcuts or default replies.",
        )
        val chat = Chat(rules)
        assertNull(chat.send("1"))
        assertNotNull(chat.send("help"))
        assertNotNull(chat.send("1"))
        assertNotNull(chat.send("1"))
        assertTrue(chat.send("1").orEmpty().contains("Local delivery details pending", ignoreCase = true))
        assertNotNull(chat.send("0"))
        assertTrue(chat.send("2").orEmpty().contains("09:00"))
    }

    @Test fun `an answer-any-message rule respects the app and excluded chat`() {
        val rules = generate(
            "Reply exactly 'Away today.' to every incoming direct message in WhatsApp Business only. " +
                "Exclude contact Demo Excluded. No first-message limit, schedule, menus or cooldown.",
        )
        val chat = Chat(rules, app = "BUSINESS")
        assertEquals("Away today.", chat.send("hello"))
        assertEquals("Away today.", chat.send("unrelated text"))
        assertNull(Chat(rules, app = "WHATSAPP").send("hello"))
        assertNull(Chat(rules, app = "CLONE").send("hello"))
        assertNull(Chat(rules, sender = "Demo Excluded", app = "BUSINESS").send("hello"))
        assertNull(Chat(rules, group = true, app = "BUSINESS").send("hello"))
    }

    @Test fun `missing contact details and prices are not fabricated`() {
        val description = "Exact starting keyword shop opens 1 Phone, 2 Email, 3 Price. I have not supplied those details. Use placeholders."
        val rules = generate(description)
        assertTrue(DraftChecks.inventedDetails(rules, description).isEmpty())
        val chat = Chat(rules)
        for (number in listOf("1", "2", "3")) {
            assertNotNull(chat.send("shop"))
            assertTrue(chat.send(number).orEmpty().contains('['))
        }
    }

    @Test fun `Hebrew menus answer numbers and leave other messages alone`() {
        val rules = generate(
            "רק ההודעה עזרה פותחת תפריט עם 1 איסוף ו-2 משלוח. איסוף עונה בדיוק ״איסוף בתיאום מראש.״ " +
                "משלוח עונה בדיוק ״פרטי המשלוח יימסרו בהמשך.״ אין מענה לכל הודעה.",
            AiDraft.Style(language = "he"),
        )
        val chat = Chat(rules)
        assertNull(chat.send("שלום"))
        assertNotNull(chat.send("עזרה"))
        assertTrue(chat.send("1").orEmpty().contains("איסוף בתיאום מראש"))
        assertNotNull(chat.send("עזרה"))
        assertTrue(chat.send("2").orEmpty().contains("פרטי המשלוח יימסרו בהמשך"))
    }

    @Test fun `Arabic menus use the displayed digit and return to the main choices`() {
        val rules = generate(
            "باللغة العربية، كلمة قائمة فقط تفتح قائمة: 1 خدمات و2 اتصال. الخيار 1 يفتح قائمة فرعية " +
                "بها 1 توصيل و0 القائمة الرئيسية. خيار التوصيل يرد «التوصيل بالتنسيق المسبق.» " +
                "وخيار الاتصال يرد «سنرد قريبًا.» اكتب أرقام الخيارات 0 و1 و2 كما هي.",
            AiDraft.Style(language = "ar"),
        )
        val chat = Chat(rules)
        assertNull(chat.send("شكرا"))
        assertNotNull(chat.send("قائمة"))
        assertNotNull(chat.send("1"))
        assertTrue(chat.send("1").orEmpty().contains("التوصيل بالتنسيق المسبق"))
        assertNotNull(chat.send("0"))
        assertTrue(chat.send("2").orEmpty().contains("سنرد قريب"))
    }

    @Test fun `a scheduled catch all rule only answers within the requested window`() {
        val rules = generate("On Mondays only from 09:00 to 12:00, reply 'Monday desk is open.' to every direct message. No other replies.")
        val monday = LocalDateTime.of(2026, 12, 14, 10, 0)
        assertEquals("Monday desk is open.", Chat(rules, date = monday).send("unrelated text"))
        assertNull(Chat(rules, date = monday.withHour(8)).send("unrelated text"))
        assertNull(Chat(rules, date = monday.plusDays(1)).send("unrelated text"))
    }

    @Test fun `an order capture copies the incoming number and leaves unrelated messages alone`() {
        val rules = generate(
            "For direct messages that contain only order followed by a space and exactly five digits, ignoring case, " +
                "reply with Received order followed by the captured digits. For example order 12345 gives Received order 12345. " +
                "No other replies.",
        )
        val chat = Chat(rules)
        assertTrue(chat.send("ORDER 93281").orEmpty().contains("Received order 93281"))
        assertNull(chat.send("order 1234"))
        assertNull(chat.send("where is order 93281"))
    }

    private class Chat(
        private val rules: List<Rule>,
        sender: String = "Synthetic chat",
        group: Boolean = false,
        app: String = "WHATSAPP",
        private val date: LocalDateTime = LocalDateTime.of(2026, 12, 13, 12, 0),
    ) {
        private val chat = Conversation(group, if (group) "Synthetic group" else null, sender, null, app)
        private val history = HistoryStore(FakePreferences())
        private var now = 1_000_000L

        fun send(text: String): String? {
            now += 5_000
            val rule = RuleEngine.select(rules, chat, text, date, now, history) ?: return null
            history.record(rule.id, chat.key, now)
            return ReplyBuilder.plan(rule, chat, text, date, Locale.ENGLISH, Random(0)).texts.joinToString("\n")
        }
    }
}
