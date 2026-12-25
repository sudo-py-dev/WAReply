// Exercises rule matching, chat filters, timing and reply text, without Android.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

class RuleEngineTest {
    @Test fun incomingTextMustBeNonblankAndWithinLimit() {
        assertFalse(TextMatcher.acceptsIncomingText(""))
        assertFalse(TextMatcher.acceptsIncomingText("   "))
        assertTrue(TextMatcher.acceptsIncomingText("x".repeat(Rule.MAX_MESSAGE)))
        assertFalse(TextMatcher.acceptsIncomingText("x".repeat(Rule.MAX_MESSAGE + 1)))
    }

    private val direct = Conversation(group = false, title = null, sender = "Dana Levi", number = "+12025550100")
    private val unknown = Conversation(group = false, title = null, sender = "+1 202-555-0199", number = null)
    private val team = Conversation(group = true, title = "Team", sender = "Omar", number = null)
    private val monday = LocalDateTime.of(2026, 11, 30, 10, 0)

    private class FakeHistory(
        val seen: Set<String> = emptySet(),
        val last: Map<String, Long> = emptyMap(),
        val turn: Map<String, Pair<String, Long>> = emptyMap(),
    ) : ReplyHistory {
        override fun isNewChat(chatKey: String) = chatKey !in seen
        override fun lastReply(ruleId: String, chatKey: String) = last["$ruleId|$chatKey"]
        override fun lastRule(chatKey: String) = turn[chatKey]
    }

    private fun rule(trigger: String = "hours", vararg replies: String = arrayOf("We open at 9")) =
        Rule(id = trigger, trigger = trigger, replies = replies.toList())

    private fun select(rules: List<Rule>, chat: Conversation = direct, body: String = "hours", history: ReplyHistory = FakeHistory()) =
        RuleEngine.select(rules, chat, body, monday, 1_000_000L, history)

    @Test fun keywordMatchingIgnoresCaseAccentsAndSpacing() {
        val contains = rule("price, cost")
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(contains, "What's the PRICE?"))
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(contains, "cost please"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(contains, "hello"))

        val exact = rule("Café  open").copy(matchType = MatchType.EXACT)
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(exact, "  cafe open "))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(exact, "is the cafe open"))

        val starts = rule("hi").copy(matchType = MatchType.STARTS_WITH)
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(starts, "Hi there"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(starts, "oh hi"))
    }

    @Test fun hebrewAndArabicMarksDoNotMatter() {
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(rule("שלום"), "שָׁלוֹם לכולם"))
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(rule("مرحبا"), "مَرْحَبًا"))
    }

    @Test fun regexUsesLinearTimeEngineAndRejectsBadPatterns() {
        val regex = rule("(?i)\\bhours\\b").copy(matchType = MatchType.REGEX)
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(regex, "What are your HOURS?"))
        assertEquals(MatchResult.INVALID, TextMatcher.evaluate("[", "x"))
        assertEquals(MatchResult.INVALID, TextMatcher.evaluate("(?<=a)b", "ab"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.evaluate("^(a+)+$", "a".repeat(2047) + "!"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(regex, "hours".repeat(500)))
    }

    @Test fun reportsProblemsBeforeSaving() {
        assertEquals(listOf(RuleProblem.TRIGGER_REQUIRED), RuleEngine.problems(rule(" , ")))
        assertEquals(listOf(RuleProblem.TRIGGER_INVALID), RuleEngine.problems(rule("[").copy(matchType = MatchType.REGEX)))
        assertEquals(listOf(RuleProblem.REPLY_REQUIRED), RuleEngine.problems(rule("hi", " ")))
        assertEquals(listOf(RuleProblem.NAME_INVALID), RuleEngine.problems(rule().copy(only = listOf("+0123"))))
        assertEquals(listOf(RuleProblem.DAYS_REQUIRED), RuleEngine.problems(rule().copy(schedule = Schedule(days = emptySet()))))
        assertTrue(RuleEngine.problems(rule("").copy(kind = TriggerKind.ANY)).isEmpty())
    }

    @Test fun firstMatchingRuleInOrderWins() {
        val first = rule("hours", "First")
        val second = rule("hours", "Second").copy(id = "b")
        assertEquals(first, select(listOf(first, second)))
        assertEquals(second, select(listOf(first.copy(enabled = false), second)))
    }

    @Test fun chatScopeAndContactFilters() {
        val groupsOnly = rule().copy(chats = ChatScope.GROUPS)
        assertNull(select(listOf(groupsOnly)))
        assertEquals(groupsOnly, select(listOf(groupsOnly), team))
        assertNull(select(listOf(rule()), team))

        val saved = rule().copy(contacts = ContactFilter.SAVED)
        val strangers = rule().copy(contacts = ContactFilter.UNKNOWN)
        assertEquals(saved, select(listOf(saved, strangers)))
        assertEquals(strangers, select(listOf(saved, strangers), unknown))
    }

    @Test fun onlyAndIgnoreListsByNameGroupOrNumber() {
        val onlyDana = rule().copy(only = listOf("dana levi"))
        assertEquals(onlyDana, select(listOf(onlyDana)))
        assertNull(select(listOf(onlyDana), unknown))

        val byNumber = rule().copy(only = listOf("+1 (202) 555-0100"))
        assertEquals(byNumber, select(listOf(byNumber)))

        val ignored = rule().copy(chats = ChatScope.ALL, only = listOf("Team"), ignore = listOf("team"))
        assertNull(select(listOf(ignored), team))
    }

    @Test fun scheduleIncludingOvernightWindows() {
        val office = Schedule(days = setOf(1, 2, 3, 4, 5), start = 9 * 60, end = 17 * 60)
        assertTrue(RuleTimes.inSchedule(office, monday))
        assertFalse(RuleTimes.inSchedule(office, monday.withHour(18)))
        assertFalse(RuleTimes.inSchedule(office, monday.plusDays(5)))

        val night = Schedule(days = setOf(1), start = 22 * 60, end = 6 * 60)
        assertTrue(RuleTimes.inSchedule(night, monday.withHour(23)))
        assertTrue(RuleTimes.inSchedule(night, monday.plusDays(1).withHour(5)))
        assertFalse(RuleTimes.inSchedule(night, monday.withHour(5)))

        assertTrue(RuleTimes.inSchedule(Schedule(days = setOf(1), start = 0, end = 0), monday))
    }

    @Test fun pauseAndFirstMessage() {
        val paused = rule().copy(pauseMinutes = 60)
        val recent = FakeHistory(last = mapOf("hours|${direct.key}" to 1_000_000L - 59 * 60_000L))
        val old = FakeHistory(last = mapOf("hours|${direct.key}" to 1_000_000L - 61 * 60_000L))
        assertNull(select(listOf(paused), history = recent))
        assertEquals(paused, select(listOf(paused), history = old))

        val welcome = rule("").copy(kind = TriggerKind.FIRST_MESSAGE)
        assertEquals(welcome, select(listOf(welcome), body = "anything"))
        assertNull(select(listOf(welcome), body = "anything", history = FakeHistory(seen = setOf(direct.key))))
    }

    @Test fun placeholdersFillOnceAndRepliesFollowMode() {
        val text = ReplyBuilder.fill("Hi {first_name}, got \"{message}\" on {day}", direct, " {name} ", monday, Locale.US)
        assertEquals("Hi Dana, got \"{name}\" on Monday", text)
        assertEquals("Team", ReplyBuilder.fill("{group}", team, "", monday, Locale.US))

        val many = rule("hours", "A", " ", "B").copy(delayMin = 5, delayMax = 5)
        val all = ReplyBuilder.plan(many, direct, "hours", monday, Locale.US, Random(1))
        assertEquals(listOf("A", "B"), all.texts)
        assertEquals(5, all.delaySeconds)
        val one = ReplyBuilder.plan(many.copy(replyMode = ReplyMode.RANDOM), direct, "hours", monday, Locale.US, Random(1))
        assertEquals(1, one.texts.size)
    }

    @Test fun endsWithAndWildcardMatchTheWholeMessage() {
        val ends = rule("please").copy(matchType = MatchType.ENDS_WITH)
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(ends, "Send the menu PLEASE"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(ends, "please send"))

        val wild = rule("price*today, *order*").copy(matchType = MatchType.WILDCARD)
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(wild, "Price for today"))
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(wild, "where is my order?"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(wild, "price tomorrow"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(wild, "the price today"))
        assertTrue(TextMatcher.wildcard("*", ""))
        assertTrue(TextMatcher.wildcard("a*a", "aa"))
        assertFalse(TextMatcher.wildcard("ab*ba", "aba"))
        assertTrue(TextMatcher.wildcard("a**b", "ab"))
    }

    @Test fun similarMatchingAllowsTyposUpToTheThreshold() {
        assertEquals(100, TextMatcher.similarity("hello", "hello"))
        assertEquals(80, TextMatcher.similarity("hello", "helo"))
        assertEquals(0, TextMatcher.similarity("", "abc"))
        assertTrue(TextMatcher.similarity("hi", "a very long message") < Rule.MIN_SIMILARITY)

        val similar = rule("opening hours").copy(matchType = MatchType.SIMILAR)
        assertEquals(MatchResult.MATCH, TextMatcher.matchesText(similar, "Openin hours"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(similar, "closing time"))
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(similar.copy(similarity = 100), "Openin hours"))
        // Out-of-range values from an old or edited file are clamped, never "match everything".
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(similar.copy(similarity = 0), "xyz"))
    }

    @Test fun theShownSimilarityAgreesWithTheMatch() {
        val similar = rule("opening hours, מחיר").copy(matchType = MatchType.SIMILAR, similarity = 80)
        // The nearest keyword counts, after accents, niqqud and capitals are set aside.
        assertEquals(92, TextMatcher.closestSimilarity(similar, "Openin hours"))
        assertEquals(100, TextMatcher.closestSimilarity(similar, "מְחִיר"))
        for (message in listOf("Openin hours", "opning hurs", "מחירר", "closing time", "x")) {
            val score = TextMatcher.closestSimilarity(similar, message)!!
            assertEquals(message, score >= 80, TextMatcher.matchesText(similar, message) == MatchResult.MATCH)
        }
        assertEquals(null, TextMatcher.closestSimilarity(rule("opening hours"), "Openin hours"))
        assertEquals(null, TextMatcher.closestSimilarity(similar, "x".repeat(Rule.MAX_MESSAGE + 1)))
    }

    @Test fun patternCapturesFillTheReply() {
        val order = rule("order (\\d+) for (\\w+)", "Order {capture_1} for {capture_2} is ready{capture_3}")
            .copy(matchType = MatchType.REGEX)
        assertEquals(listOf("42", "Dana"), TextMatcher.captures(order, "order 42 for Dana"))
        assertEquals(emptyList<String>(), TextMatcher.captures(order, "Order 42 for Dana"))
        val planned = ReplyBuilder.plan(order, direct, "order 42 for Dana", monday, Locale.US, Random(1))
        assertEquals(listOf("Order 42 for Dana is ready"), planned.texts)
        assertEquals(emptyList<String>(), TextMatcher.captures(rule("order"), "order 42"))
        assertEquals(emptyList<String>(), TextMatcher.captures(order.copy(trigger = "("), "x"))
    }

    @Test fun datePartsAndLastNameFill() {
        val evening = LocalDateTime.of(2026, 3, 5, 18, 7)
        assertEquals("18:07 5 March 2026", ReplyBuilder.fill("{hour}:{minute} {day_of_month} {month} {year}", direct, "", evening, Locale.US))
        assertEquals("Levi", ReplyBuilder.fill("{last_name}", direct, "", evening, Locale.US))
        assertEquals("", ReplyBuilder.fill("{last_name}", team, "", evening, Locale.US))
        assertEquals("Cohen", ReplyBuilder.fill("{last_name}", direct.copy(sender = "Dana Ruth Cohen"), "", evening, Locale.US))
    }

    @Test fun dontReplyRulesNeedNoTextAndWinTheirTurn() {
        val exception = rule("price").copy(id = "x", silent = true, replies = listOf(""))
        assertEquals(emptyList<RuleProblem>(), RuleEngine.problems(exception))
        val catchAll = rule("").copy(id = "all", kind = TriggerKind.ANY)
        assertEquals(exception, select(listOf(exception, catchAll), body = "what's the price"))
        assertEquals(catchAll, select(listOf(exception, catchAll), body = "hello"))
    }

    @Test fun onceRulesAnswerEachChatOnlyOnce() {
        val once = rule().copy(once = true)
        assertEquals(once, select(listOf(once)))
        val longAgo = FakeHistory(last = mapOf("${once.id}|${direct.key}" to 1L))
        assertNull(select(listOf(once), history = longAgo))
        assertEquals(once, select(listOf(once), chat = unknown, history = longAgo))
    }

    @Test fun nameListsAcceptWildcards() {
        assertTrue(ChatMatcher.listed(listOf("dana*"), direct))
        assertFalse(ChatMatcher.listed(listOf("tim*"), direct))
        assertTrue(ChatMatcher.listed(listOf("+1 202*"), direct))
        assertTrue(ChatMatcher.listed(listOf("+1202555*"), unknown))
        assertFalse(ChatMatcher.listed(listOf("+44*"), direct))
        assertTrue(ChatMatcher.listed(listOf("te*"), team))
        // A lone * would silently match everyone, so it names nobody.
        assertFalse(ChatMatcher.listed(listOf("*"), direct))
        assertEquals(emptyList<RuleProblem>(), RuleEngine.problems(rule().copy(ignore = listOf("+972*"))))
        assertEquals(listOf(RuleProblem.NAME_INVALID), RuleEngine.problems(rule().copy(ignore = listOf("+0123"))))
    }

    @Test fun followUpsAnswerOnlyRightAfterTheirParentInTheSameChat() {
        val menu = rule("menu", "1 Prices, 2 Hours").copy(id = "menu")
        val catchAll = rule("").copy(id = "any", kind = TriggerKind.ANY)
        val prices = rule("1", "Prices start at 10").copy(id = "p", parentId = "menu", matchType = MatchType.EXACT, followUpMinutes = 10)
        val rules = listOf(menu, catchAll, prices)
        val now = 1_000_000L
        val afterMenu = FakeHistory(turn = mapOf(direct.key to ("menu" to now - 9 * 60_000L)))

        // Right after the menu, the follow-up wins over the earlier catch-all rule.
        assertEquals(prices, select(rules, body = "1", history = afterMenu))
        // Without the menu, after it expired, after another rule, or in another chat: no follow-up.
        assertEquals(catchAll, select(rules, body = "1"))
        assertEquals(catchAll, select(rules, body = "1", history = FakeHistory(turn = mapOf(direct.key to ("menu" to now - 11 * 60_000L)))))
        assertEquals(catchAll, select(rules, body = "1", history = FakeHistory(turn = mapOf(direct.key to ("any" to now)))))
        assertEquals(catchAll, select(rules, unknown, body = "1", history = afterMenu))
        // A non-matching answer falls through to the ordinary rules.
        assertEquals(catchAll, select(rules, body = "3", history = afterMenu))
    }

    @Test fun treeDropsBrokenFollowUpsAndMovesAmongSiblings() {
        val top = rule().copy(id = "a")
        val child = rule().copy(id = "b", parentId = "a")
        val grandchild = rule().copy(id = "c", parentId = "b")
        val orphan = rule().copy(id = "d", parentId = "missing")
        val loopX = rule().copy(id = "x", parentId = "y")
        val loopY = rule().copy(id = "y", parentId = "x")
        assertEquals(listOf(top, child, grandchild), RuleTree.connected(listOf(top, child, grandchild, orphan, loopX, loopY)))
        assertEquals(setOf("a", "b", "c"), RuleTree.family(listOf(top, child, grandchild, orphan), "a"))

        var chain = listOf(top)
        for (level in 1..Rule.MAX_DEPTH + 1) chain = chain + rule().copy(id = "$level", parentId = chain.last().id)
        assertEquals(Rule.MAX_DEPTH + 1, RuleTree.connected(chain).size)

        val sibling = rule().copy(id = "s", parentId = "a")
        val list = listOf(child, top, sibling)
        assertEquals(listOf(sibling, top, child), RuleTree.move(list, "b", 1))
        assertEquals(list, RuleTree.move(list, "b", -1))
    }

    @Test fun acceptsOnlyInternationalPhoneNumbers() {
        assertEquals("+12025550100", ChatMatcher.phoneNumber("+1 (202) 555-0100"))
        assertEquals("+12025550100", ChatMatcher.phoneNumber("\u202A+1\u00A0202\u200E 555\u200F-0100\u202C"))
        assertEquals("+12025550100", ChatMatcher.phoneNumber("+١ (٢٠٢) ٥٥٥-٠١٠٠"))
        assertNull(ChatMatcher.phoneNumber("2025550100"))
        assertNull(ChatMatcher.phoneNumber("+02025550100"))
        assertNull(ChatMatcher.phoneNumber("+12025550100;ext=1"))
    }

    @Test fun storeDropsMalformedDataAndClampsValues() {
        assertTrue(RuleJson.decode("not json").isEmpty())
        val decoded = RuleJson.decode("""[{"id":"a","delayMin":900,"delayMax":1,"replies":[],"extra":1},{"id":"a"}]""")
        assertEquals(1, decoded.size)
        assertEquals(Rule.MAX_DELAY, decoded[0].delayMin)
        assertEquals(Rule.MAX_DELAY, decoded[0].delayMax)
        assertEquals(listOf(""), decoded[0].replies)
        val rules = listOf(rule().copy(schedule = Schedule(days = setOf(1, 9))))
        assertEquals(setOf(1), RuleJson.decode(RuleJson.encode(rules))[0].schedule?.days)
    }
}

class ReplyGapsTest {
    private val rule = Rule(id = "r", replies = listOf("a", "b", "c"))

    @Test fun `without a delay replies go out close together`() {
        assertEquals(listOf(1_500L, 1_500L), ReplyBuilder.gaps(rule, 2, kotlin.random.Random(1)))
    }

    @Test fun `with a delay each reply waits its own time inside the range`() {
        val d = rule.copy(delayMin = 10, delayMax = 20)
        val gaps = ReplyBuilder.gaps(d, 5, kotlin.random.Random(7))
        assertEquals(5, gaps.size)
        assertTrue(gaps.all { it in 10_000L..20_000L })
        assertTrue("gaps differ", gaps.toSet().size > 1)
    }

    @Test fun `a one second delay never goes below the pause between messages`() {
        val d = rule.copy(delayMin = 1, delayMax = 1)
        assertEquals(listOf(1_500L), ReplyBuilder.gaps(d, 1, kotlin.random.Random(1)))
    }

    @Test fun `the count is limited and odd delays are clamped`() {
        assertEquals(Rule.MAX_REPLIES, ReplyBuilder.gaps(rule, 99, kotlin.random.Random(1)).size)
        assertEquals(0, ReplyBuilder.gaps(rule, -3, kotlin.random.Random(1)).size)
        val wild = rule.copy(delayMin = 9999, delayMax = 99999)
        assertTrue(ReplyBuilder.gaps(wild, 3, kotlin.random.Random(1)).all { it == Rule.MAX_DELAY * 1000L })
    }
}
