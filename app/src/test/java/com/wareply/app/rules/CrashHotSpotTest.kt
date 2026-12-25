// The places most likely to crash or freeze the app, fed the worst input they can get.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

class CrashHotSpotTest {
    private val chat = Conversation(group = false, title = null, sender = "Dana Levi", number = "+12025550100")
    private val now = LocalDateTime.of(2026, 12, 4, 10, 0)

    private object NoHistory : ReplyHistory {
        override fun isNewChat(chatKey: String) = true
        override fun lastReply(ruleId: String, chatKey: String): Long? = null
        override fun lastRule(chatKey: String): Pair<String, Long>? = null
    }

    private fun regexRule(pattern: String) =
        Rule(id = "r", kind = TriggerKind.TEXT, matchType = MatchType.REGEX, trigger = pattern, replies = listOf("{capture_1}"))

    /** Fails if [block] takes longer than [seconds]: a runaway pattern would otherwise hang the test run. */
    private fun <T> within(seconds: Long, block: () -> T): T {
        var result: Result<T>? = null
        val worker = Thread { result = runCatching(block) }.apply { isDaemon = true; start() }
        worker.join(seconds * 1000)
        assertTrue("took longer than ${seconds}s", !worker.isAlive)
        return result!!.getOrThrow()
    }

    @Test
    fun runawayPatternsStopQuicklyAndCountAsNoMatch() {
        val message = "a".repeat(Rule.MAX_MESSAGE - 1) + "!"
        for (pattern in listOf("(a+)+$", "^(a|a)*$", "(a|aa)+$", "(.*a){12}$", "^(([a-z])+.)+[A-Z]([a-z])+$")) {
            assertEquals(pattern, MatchResult.NO_MATCH, within(5) { TextMatcher.evaluate(pattern, message) })
            assertEquals(pattern, emptyList<String>(), within(5) { TextMatcher.captures(regexRule(pattern), message) })
        }
    }

    @Test
    fun aStackOverflowInTheRegexEngineIsCaught() {
        // A tiny stack makes the regex engine's recursion overflow on a message it would handle normally.
        var result: Result<MatchResult>? = null
        val small = Thread(null, { result = runCatching { TextMatcher.evaluate("(a|b)*c", "ab".repeat(1000)) } }, "small", 32 * 1024)
        small.start()
        small.join(10_000)
        assertEquals(MatchResult.NO_MATCH, result!!.getOrThrow())
    }

    @Test
    fun realPatternsStayWithinTheBudget() {
        val longText = "x".repeat(Rule.MAX_MESSAGE - 8) + " code 42"
        assertEquals(MatchResult.MATCH, TextMatcher.evaluate("(?i)code (\\d+)", longText))
        assertEquals(listOf("42"), TextMatcher.captures(regexRule("(?i)code (\\d+)"), longText))
        // The slowest everyday pattern: a leading .* that fails at every start position.
        assertEquals(MatchResult.NO_MATCH, TextMatcher.evaluate(".*zzz", "y".repeat(Rule.MAX_MESSAGE)))
        assertEquals(MatchResult.MATCH, TextMatcher.evaluate(".*end$", "y".repeat(Rule.MAX_MESSAGE - 3) + "end"))
    }

    @Test
    fun invalidPatternsNeverThrow() {
        for (pattern in listOf("(", "[", "*", "a{2,1}", "\\", "(?<n>a)\\k<m>", "x".repeat(Rule.MAX_TRIGGER + 1))) {
            assertEquals(pattern, MatchResult.INVALID, TextMatcher.evaluate(pattern, "abc"))
            assertEquals(emptyList<String>(), TextMatcher.captures(regexRule(pattern), "abc"))
        }
    }

    @Test
    fun randomRulesAndMessagesNeverCrashTheEngine() {
        val random = Random(42)
        val pieces = listOf(
            "a", "*", "+", "?", "(", ")", "[", "]", "{", "}", "|", "\\", ".", "^", "$", "שלום", "مرحبا",
            "🍕", "́", " ", ",", "{name}", "{capture_9}", "\n", "\u0000", "Ⓐ", "ß", "İ",
        )
        fun junk(max: Int) = buildString { repeat(random.nextInt(max)) { append(pieces.random(random)) } }
        repeat(3_000) {
            val rule = Rule(
                id = "r$it",
                kind = TriggerKind.entries.random(random),
                matchType = MatchType.entries.random(random),
                trigger = junk(40),
                replies = listOf(junk(20), junk(20)),
                similarity = random.nextInt(-10, 200),
                delayMin = random.nextInt(-5, 500),
                delayMax = random.nextInt(-5, 500),
                only = listOf(junk(10), "+" + junk(8)),
                ignore = listOf(junk(10), "*"),
            )
            val body = junk(120)
            val who = Conversation(random.nextBoolean(), junk(10).ifEmpty { null }, junk(10).ifEmpty { null }, junk(6).ifEmpty { null })
            val (picked, _) = RuleEngine.decide(listOf(rule), who, body, now, 0L, NoHistory)
            if (picked != null) ReplyBuilder.plan(picked, who, body, now, Locale.ROOT, random)
            RuleEngine.problems(rule)
        }
    }

    @Test
    fun aReplyPlanSurvivesBrokenNumbers() {
        val rule = Rule(id = "r", trigger = "hi", replies = listOf("", " ", "ok"), delayMin = 400, delayMax = -3)
        val plan = ReplyBuilder.plan(rule, chat, "hi", now, Locale.ROOT, Random(1))
        assertEquals(listOf("ok"), plan.texts)
        assertTrue(plan.delaySeconds in 0..Rule.MAX_DELAY)
    }

    @Test
    fun corruptedBackupsAndStoredRulesNeverThrow() {
        val rules = (1..Rule.MAX_RULES).map { i ->
            Rule(
                id = "id$i", parentId = if (i % 5 == 0) "id${i - 1}" else null, trigger = "k$i", replies = listOf("r$i"),
                only = listOf("Dana", "+12025550100"),
            )
        }
        val backup = Backup.export(rules)
        val stored = RuleJson.encode(rules)
        assertEquals(Rule.MAX_RULES, Backup.read(backup)?.size)
        val random = Random(7)
        val noise = "{}[]\",:\\0123456789-truefalsenul ابגד🍕\u0000\uD800"
        repeat(2_000) {
            for (source in listOf(backup, stored)) {
                val broken = StringBuilder(source).apply {
                    repeat(1 + random.nextInt(6)) {
                        val at = random.nextInt(length)
                        when (random.nextInt(3)) {
                            0 -> setCharAt(at, noise.random(random))
                            1 -> deleteCharAt(at)
                            else -> insert(at, noise.random(random))
                        }
                    }
                }.toString()
                Backup.read(broken)
                RuleJson.decode(broken)
            }
        }
        for (hostile in listOf("", "null", "[]", "{}", "[".repeat(100_000), "{\"a\":".repeat(50_000), "\"" + "x".repeat(2_000_000))) {
            Backup.read(hostile)
            assertEquals(emptyList<Rule>(), RuleJson.decode(hostile))
        }
        // A rule that is its own parent is repaired into a top-level rule; a parent loop is dropped.
        assertEquals(listOf<String?>(null), RuleJson.decode("[{\"id\":\"a\",\"parentId\":\"a\"}]").map { it.parentId })
        assertEquals(emptyList<Rule>(), RuleJson.decode("[{\"id\":\"a\",\"parentId\":\"b\"},{\"id\":\"b\",\"parentId\":\"a\"}]"))
    }
}
