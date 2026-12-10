// Version ordering, release selection from GitHub's list and checksum line parsing.
package com.wareply.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleasesTest {
    private fun v(text: String) = requireNotNull(Version.parse(text)) { text }

    @Test
    fun ordersVersionsLikeSemVer() {
        val ordered = listOf(
            "0.1.0-alpha.1", "0.1.0-alpha.2", "0.1.0-alpha.10", "0.1.0-alpha.beta",
            "0.1.0-beta", "0.1.0-beta.2", "0.1.0-rc.1", "0.1.0", "0.1.1", "0.2.0", "1.0.0",
        ).map(::v)
        assertEquals(ordered, ordered.shuffled(kotlin.random.Random(7)).sorted())
        assertEquals(0, v("v1.2.3").compareTo(v("1.2.3")))
    }

    @Test
    fun rejectsMalformedVersions() {
        listOf("", "1", "1.2", "1.2.3.4", "1.2.x", "01.2.3-", "1.2.3-", "1.2.3-01", "1.2.3-a..b", "1.2.3 ", "9999999.0.0")
            .forEach { assertNull(it, Version.parse(it)) }
    }

    private fun release(tag: String, pre: Boolean = false, draft: Boolean = false, assets: Boolean = true): String {
        val name = "WAReply-${tag.removePrefix("v")}.apk"
        val files = if (assets) """[{"name":"$name"},{"name":"$name.sha256"}]""" else "[]"
        return """{"tag_name":"$tag","draft":$draft,"prerelease":$pre,"assets":$files,"extra":1}"""
    }

    @Test
    fun picksNewestUsableRelease() {
        val body = "[" + listOf(
            release("v0.3.0", draft = true),
            release("v0.2.1", assets = false),
            release("v0.2.0"),
            release("v0.1.0"),
            release("v0.4.0-beta.1", pre = true),
            release("nonsense"),
        ).joinToString(",") + "]"
        assertEquals(v("0.2.0"), Releases.newest(body, v("0.1.0"))?.version)
        // Someone on a pre-release also gets newer pre-releases.
        assertEquals(v("0.4.0-beta.1"), Releases.newest(body, v("0.1.0-alpha.1"))?.version)
        assertNull(Releases.newest(body, v("0.2.0")))
    }

    @Test
    fun ignoresMislabelledPrereleaseOnStableInstall() {
        // A tag with a pre-release suffix that GitHub didn't flag is still not offered to stable installs.
        val body = "[" + release("v0.5.0-rc.1") + "]"
        assertNull(Releases.newest(body, v("0.4.0")))
    }

    @Test
    fun survivesBadJson() {
        listOf("", "{}", "[", "null", "[1,2]", """[{"tag_name":5}]""").forEach {
            assertNull(it, Releases.newest(it, v("0.1.0")))
        }
    }

    @Test
    fun carriesTheNewestReleaseNotes() {
        val withNotes = """{"tag_name":"v0.2.0","assets":[{"name":"WAReply-0.2.0.apk"},{"name":"WAReply-0.2.0.apk.sha256"}],""" +
            """"body":"### Fixed\n- Replies arrive again"}"""
        val withoutNotes = """{"tag_name":"v0.1.5","assets":[{"name":"WAReply-0.1.5.apk"},{"name":"WAReply-0.1.5.apk.sha256"}],"body":null}"""
        val found = Releases.newest("[$withoutNotes,$withNotes]", v("0.1.0"))
        assertEquals(
            listOf(ReleaseNote(ReleaseNote.Kind.HEADING, "Fixed"), ReleaseNote(ReleaseNote.Kind.BULLET, "Replies arrive again")),
            found?.notes,
        )
        assertEquals(emptyList<ReleaseNote>(), Releases.newest("[$withoutNotes]", v("0.1.0"))?.notes)
    }

    @Test
    fun downloadPercentNeedsAKnownSize() {
        assertNull(Releases.percent(10, -1))
        assertNull(Releases.percent(10, 0))
        assertEquals(0, Releases.percent(0, 200))
        assertEquals(50, Releases.percent(100, 200))
        assertEquals(100, Releases.percent(300, 200))
    }

    @Test
    fun readsChecksumLines() {
        val hash = "a".repeat(64)
        assertEquals(hash, Releases.checksum("$hash  WAReply-1.0.0.apk\n", "WAReply-1.0.0.apk"))
        assertEquals(hash, Releases.checksum("$hash *WAReply-1.0.0.apk", "WAReply-1.0.0.apk"))
        assertNull(Releases.checksum("$hash  other.apk", "WAReply-1.0.0.apk"))
        assertNull(Releases.checksum("${"A".repeat(64)}  WAReply-1.0.0.apk", "WAReply-1.0.0.apk"))
        assertNull(Releases.checksum("abc  WAReply-1.0.0.apk", "WAReply-1.0.0.apk"))
        assertTrue(Release(v("1.0.0")).apkName == "WAReply-1.0.0.apk")
    }
}
