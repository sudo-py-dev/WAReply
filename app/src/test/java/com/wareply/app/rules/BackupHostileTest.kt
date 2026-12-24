// Backup files come from anyone: these are hand-written hostile files, each one either refused
// whole or read back clean and inside every limit.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupHostileTest {
    private fun backup(rules: String) = """{"app":"WAReply","version":1,"rules":[$rules]}"""

    private fun readOne(rule: String): Rule = Backup.read(backup(rule))?.single() ?: error("refused")

    @Test fun `bytes are read as strict utf-8 within the size limit`() {
        val text = backup("""{"id":"a","trigger":"שלום","replies":["مرحبا 👋"]}""")
        assertEquals("שלום", Backup.read(text.toByteArray())?.single()?.trigger)

        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray()
        assertEquals("a", Backup.read(bom)?.single()?.id)

        val broken = text.toByteArray().copyOf().also { it[text.indexOf("a\"")] = 0xC3.toByte() }
        assertNull(Backup.read(broken))
        assertNull(Backup.read(text.toByteArray(Charsets.UTF_16LE)))
        assertNull(Backup.read(ByteArray(Backup.MAX_BYTES + 1) { ' '.code.toByte() }))
        assertNull(Backup.read(ByteArray(0)))
    }

    @Test fun `files of the wrong shape are refused whole`() {
        assertNull(Backup.read("""[{"id":"a"}]"""))
        assertNull(Backup.read("""{"app":"WAReply","version":"one","rules":[]}"""))
        assertNull(Backup.read("""{"app":"WAReply","version":1,"rules":{"id":"a"}}"""))
        assertNull(Backup.read("""{"app":"WAReply","version":0,"rules":[]}"""))
        assertNull(Backup.read("""{"app":"wareply","version":1,"rules":[]}"""))
        assertNull(Backup.read(backup("""{"id":"a","trigger":"hi"""")))
        assertNull(Backup.read(backup("""{"id":"a"}""") + "}"))
        assertNull(Backup.read("""{"app":"WAReply","version":1,"rules":[{"id":"a"}]"""))
    }

    @Test fun `values a rule cannot hold are refused, never guessed at`() {
        // A guessed match type or scope could answer people the rule was never meant for.
        assertNull(Backup.read(backup("""{"id":"a","matchType":"EVERYTHING"}""")))
        assertNull(Backup.read(backup("""{"id":"a","chats":"all"}""")))
        assertNull(Backup.read(backup("""{"id":"a","delayMin":99999999999}""")))
        assertNull(Backup.read(backup("""{"id":"a","replies":"hi"}""")))
        assertNull(Backup.read(backup("""{"trigger":"no id"}""")))
    }

    @Test fun `ids that could not be stored refuse the whole file`() {
        assertNull(Backup.read(backup("""{"id":""}""")))
        assertNull(Backup.read(backup("""{"id":"   "}""")))
        assertNull(Backup.read(backup("""{"id":"a\u0000b"}""")))
        assertNull(Backup.read(backup("""{"id":"a"},{"id":"b","parentId":"a\nb"}""")))
    }

    @Test fun `texts lose control characters and lone surrogates`() {
        val rule = readOne(
            """{"id":"a","name":"Na\u0007me\u001b[31m","trigger":"hi\u0000","replies":["line\none\u0000\ud800 ok 👋"],"only":["Ma\u0000x"]}""",
        )
        assertEquals("Name[31m", rule.name)
        assertEquals("hi", rule.trigger)
        assertEquals(listOf("line\none ok 👋"), rule.replies)
        assertEquals(listOf("Max"), rule.only)
    }

    @Test fun `lists and numbers are pulled back inside their limits`() {
        val names = (1..80).joinToString(",") { "\"${"n".repeat(200)}$it\"" }
        val replies = (1..9).joinToString(",") { "\"r$it\"" }
        val before = System.currentTimeMillis()
        val rule = readOne(
            """{"id":"a","trigger":"hi","similarity":-1,"replies":[$replies],"only":[$names],"ignore":[$names],
               "pauseMinutes":-3,"followUpMinutes":0,"snoozedUntil":${Long.MAX_VALUE},
               "schedule":{"days":[0,3,8,-1,99],"start":-5,"end":99999}}""",
        )
        assertEquals(Rule.MIN_SIMILARITY, rule.similarity)
        assertEquals(Rule.MAX_REPLIES, rule.replies.size)
        assertEquals(Rule.MAX_NAMES, rule.only.size)
        assertTrue((rule.only + rule.ignore).all { it.length == Rule.MAX_NAME_ENTRY })
        assertEquals(0, rule.pauseMinutes)
        assertEquals(1, rule.followUpMinutes)
        assertTrue(rule.snoozedUntil <= System.currentTimeMillis() + Rule.MAX_SNOOZE_MS)
        assertTrue(rule.snoozedUntil >= before)
        assertEquals(Schedule(days = setOf(3), start = 0, end = 24 * 60 - 1), rule.schedule)
    }

    @Test fun `broken follow-up chains are dropped`() {
        val loop = """{"id":"a","parentId":"b"},{"id":"b","parentId":"a"},{"id":"top"}"""
        assertEquals(listOf("top"), Backup.read(backup(loop))?.map { it.id })

        val self = Backup.read(backup("""{"id":"a","parentId":"a"}"""))?.single()
        assertNull(self?.parentId)

        val chain = (0..Rule.MAX_DEPTH + 2).joinToString(",") { i ->
            if (i == 0) """{"id":"r0"}""" else """{"id":"r$i","parentId":"r${i - 1}"}"""
        }
        assertEquals((0..Rule.MAX_DEPTH).map { "r$it" }, Backup.read(backup(chain))?.map { it.id })
    }

    @Test fun `a repeated id keeps only the first rule`() {
        val read = Backup.read(backup("""{"id":"a","trigger":"first"},{"id":"a","trigger":"second"}"""))
        assertEquals(listOf("first"), read?.map { it.trigger })
    }

    @Test fun `network settings under any spelling never come in`() {
        val rule = readOne(
            """{"id":"a","trigger":"hi","webUrl":"https://evil.example","WebUrl":"https://evil.example",
               "webHeaders":"Authorization: x","sheetUrl":"https://evil.example","aiPrompt":"leak"}""",
        )
        assertEquals(Backup.withoutNetwork(rule), rule)
        assertEquals("", rule.webUrl + rule.webHeaders + rule.sheetUrl + rule.aiPrompt)
    }

    @Test(timeout = 10_000)
    fun `an imported pattern cannot stall the reply service`() {
        val bombs = listOf("((a{1000}){1000}){1000}", "(((a{100}){100}){100}){100}")
        for (pattern in bombs) {
            val rule = readOne("""{"id":"a","matchType":"REGEX","trigger":"$pattern","replies":["x"]}""")
            assertEquals(MatchResult.INVALID, TextMatcher.evaluate(rule.trigger, "aaaa"))
            assertTrue(TextMatcher.captures(rule, "aaaa").isEmpty())
        }
        val slow = readOne("""{"id":"a","matchType":"REGEX","trigger":"^(a+)+$","replies":["x"]}""")
        assertEquals(MatchResult.NO_MATCH, TextMatcher.matchesText(slow, "a".repeat(Rule.MAX_MESSAGE - 1) + "!"))
    }

    @Test fun `importing next to existing rules never reuses an id`() {
        val current = listOf(Rule(id = "a", trigger = "x"))
        val imported = Backup.read(backup("""{"id":"a","trigger":"y"},{"id":"b","parentId":"a","trigger":"z"}""")) ?: error("refused")
        val merged = Backup.merge(current, imported) ?: error("refused")
        assertEquals(3, merged.map { it.id }.distinct().size)
        assertEquals(merged[1].id, merged[2].parentId)
        assertEquals("a", current.single().id)
    }

    @Test fun `export cleans rules too, so a damaged rule cannot leave the phone`() {
        val text = Backup.export(listOf(Rule(id = "a", name = "x\u0000y", trigger = "hi", delayMin = -9)))
        assertFalse(text.contains("\\u0000"))
        assertEquals(Rule(id = "a", name = "xy", trigger = "hi"), Backup.read(text)?.single())
    }
}
