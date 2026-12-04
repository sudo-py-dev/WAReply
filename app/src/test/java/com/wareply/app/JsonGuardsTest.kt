// Stored and downloaded JSON that is oversized, too deep or damaged must be dropped without
// costing time or crashing, and a normal value must still load.
package com.wareply.app

import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.ReplyLog
import com.wareply.app.rules.boundedJson
import com.wareply.app.stats.Stats
import com.wareply.app.stats.StatsStore
import com.wareply.app.update.Releases
import com.wareply.app.update.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonGuardsTest {
    private val deep = "[".repeat(50_000) + "]".repeat(50_000)
    private val installed = requireNotNull(Version.parse("0.1.0"))

    @Test fun guardCountsDepthSeparatorsAndSize() {
        assertTrue(boundedJson("""{"a":[1,2,3]}""", 100, 3, 10))
        assertFalse(boundedJson("""{"a":[[1]]}""", 100, 2, 10))
        assertFalse(boundedJson("[1,2,3,4]", 100, 3, 2))
        assertFalse(boundedJson("[1,2,3,4]", 5, 3, 10))
        assertFalse(boundedJson("""{"a":""", 100, 3, 10))
        assertFalse(boundedJson("]", 100, 3, 10))
    }

    @Test fun bracketsInsideStringsDoNotCount() {
        assertTrue(boundedJson("""{"a":"[[[[[[,,,,,,\"]]]"}""", 100, 1, 0))
    }

    @Test fun statsRejectOversizedDeepAndDamagedValues() {
        assertEquals(Stats(), StatsStore.decode(deep))
        assertEquals(Stats(), StatsStore.decode("""{"days":{},"rules":{"a":1},"pad":"${"x".repeat(StatsStore.MAX_JSON_CHARS)}"}"""))
        assertEquals(Stats(), StatsStore.decode("\u0000\ud800{"))
        assertEquals(Stats(), StatsStore.decode(""))
    }

    @Test fun normalStatsStillLoad() {
        val loaded = StatsStore.decode("""{"days":{"2026-12-03":{"received":3,"replied":2}},"rules":{"a":2},"totalReplies":2}""")
        assertEquals(2, loaded.totalReplies)
        assertEquals(2, loaded.rules["a"])
    }

    @Test fun replyLogRejectsOversizedDeepAndDamagedValues() {
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode(deep))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode("[" + "{\"at\":1}," .repeat(100_000) + "{}]"))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode("[{\"at\":\"x\"}"))
        assertEquals(emptyList<LogEntry>(), ReplyLog.decode(" "))
    }

    @Test fun normalReplyLogStillLoads() {
        val entries = listOf(LogEntry(at = 5, chat = "Dana", outcome = Outcome.REPLIED, ruleName = "Hello"))
        assertEquals(entries, ReplyLog.decode(ReplyLog.encode(entries)))
    }

    @Test fun releaseListRejectsOversizedAndDeepBodies() {
        assertNull(Releases.newest(deep, installed))
        assertNull(Releases.newest("[" + "{\"tag_name\":\"v9.0.0\"}," .repeat(60_000) + "{}]", installed))
        assertNull(Releases.newest("\u0000", installed))
        assertNull(Releases.newest("", installed))
    }

    @Test fun normalReleaseListStillWorks() {
        val body = """[{"tag_name":"v0.2.0","draft":false,"prerelease":false,"assets":[{"name":"WAReply-0.2.0.apk"},{"name":"WAReply-0.2.0.apk.sha256"}]}]"""
        assertEquals(requireNotNull(Version.parse("0.2.0")), Releases.newest(body, installed)?.version)
    }
}
