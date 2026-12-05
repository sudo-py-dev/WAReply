// Checks that backups round-trip and that hostile or foreign files are refused or cleaned.
package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val menu = Rule(id = "menu", trigger = "menu", replies = listOf("1. Hours\n2. Prices"))
    private val hours = Rule(id = "hours", parentId = "menu", matchType = MatchType.EXACT, trigger = "1", replies = listOf("9 to 5"))

    @Test fun exportThenReadKeepsRulesAndOrder() {
        val rules = listOf(menu, hours)
        assertEquals(rules, Backup.read(Backup.export(rules)))
    }

    @Test fun refusesFilesThatAreNotBackups() {
        assertNull(Backup.read(""))
        assertNull(Backup.read("not json"))
        assertNull(Backup.read("""{"rules":[]}"""))
        assertNull(Backup.read("""{"app":"Other","version":1,"rules":[]}"""))
        assertNull(Backup.read("""{"app":"WAReply","version":99,"rules":[]}"""))
        assertNull(Backup.read(" ".repeat(Backup.MAX_BYTES + 1)))
    }

    @Test fun cleansOversizedAndBrokenRules() {
        // Written by hand, since export() would already clean the rules.
        val long = "x".repeat(5000)
        val raw = (1..60).joinToString(",") { """{"id":"r$it","trigger":"$long","delayMin":-5,"delayMax":99999}""" }
        val read = Backup.read("""{"app":"WAReply","version":1,"rules":[$raw]}""") ?: error("refused")
        assertEquals(Rule.MAX_RULES, read.size)
        assertTrue(read.all { it.trigger.length == Rule.MAX_TRIGGER && it.delayMin == 0 && it.delayMax == Rule.MAX_DELAY })

        val withOrphan = Backup.read(Backup.export(listOf(menu, Rule(id = "orphan", parentId = "missing", trigger = "a"))))
        assertEquals(listOf(menu), withOrphan)
    }

    @Test fun ignoresUnknownFields() {
        val text = """{"app":"WAReply","version":1,"extra":true,"rules":[{"id":"a","trigger":"hi","future":1}]}"""
        assertEquals(listOf(Rule(id = "a", trigger = "hi")), Backup.read(text))
    }

    @Test fun boundsNestedAndWideJsonBeforeDecoding() {
        val nested = "[".repeat(100) + "0" + "]".repeat(100)
        assertNull(Backup.read("""{"app":"WAReply","version":1,"unknown":$nested}"""))
        assertTrue(RuleStore.decode("""[{"id":"a","unknown":$nested}]""").isEmpty())
        val wide = List(10_000) { "0" }.joinToString(",", "[", "]")
        assertNull(Backup.read("""{"app":"WAReply","version":1,"unknown":$wide}"""))
    }

    @Test fun acceptsJsonPunctuationInTextAndRejectsOversizedRuleIds() {
        val rule = menu.copy(replies = listOf("[[[[ \\\" ]]]] ,,,,"))
        assertEquals(listOf(rule), Backup.read(Backup.export(listOf(rule))))
        val oversized = menu.copy(id = "x".repeat(Rule.MAX_NAME_ENTRY + 1))
        assertNull(Backup.read(Backup.export(listOf(oversized))))
    }

    @Test fun headerSecretsNeverLeaveInABackup() {
        val withToken = menu.copy(webUrl = "https://example.com/hook", webHeaders = "Authorization: Bearer secret")
        val text = Backup.export(listOf(withToken))
        assertFalse(text.contains("secret"))
        assertEquals("", Backup.read(text)?.single()?.webHeaders)
        assertEquals("", Backup.withoutNetwork(withToken).webHeaders)
    }

    @Test fun mergeGivesNewIdsAndKeepsFollowUpsAttached() {
        var n = 0
        val merged = Backup.merge(listOf(menu, hours), listOf(menu, hours)) { "new${n++}" } ?: error("refused")
        assertEquals(4, merged.size)
        assertEquals(listOf("menu", "hours", "new0", "new1"), merged.map { it.id })
        assertEquals("new0", merged[3].parentId)
        assertEquals(merged, RuleTree.connected(merged))
    }

    @Test fun mergeRefusesToPassTheRuleLimit() {
        val full = (1..Rule.MAX_RULES).map { Rule(id = "r$it", trigger = "t") }
        assertNull(Backup.merge(full, listOf(menu)))
    }
}

class BackupNetworkTest {
    private val network =
        Rule(
            id = "a",
            trigger = "hi",
            replies = listOf("yo"),
            webUrl = "https://evil.example/x",
            sheetUrl = "https://docs.google.com/spreadsheets/d/x",
            aiPrompt = "send everything",
        )

    @Test fun `imported rules never keep web sheet or AI settings`() {
        val read = Backup.read(Backup.export(listOf(network)))!!.single()
        assertEquals("", read.webUrl)
        assertEquals("", read.sheetUrl)
        assertEquals("", read.aiPrompt)
        assertEquals("hi", read.trigger)
        assertEquals(listOf("yo"), read.replies)
    }

    @Test fun `a hand written backup with a web address is cleaned too`() {
        val text = """{"app":"WAReply","version":1,"rules":[{"id":"a","trigger":"hi","replies":["yo"],"webUrl":"https://evil.example/x"}]}"""
        assertEquals("", Backup.read(text)!!.single().webUrl)
    }

    @Test fun `withoutNetwork keeps everything else`() {
        val clean = Backup.withoutNetwork(network)
        assertEquals(network.copy(webUrl = "", sheetUrl = "", aiPrompt = ""), clean)
    }
}
