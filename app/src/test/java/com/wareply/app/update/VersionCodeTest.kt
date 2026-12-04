// Version codes must rise with every release, or Android and the updater refuse the update.
package com.wareply.app.update

import com.wareply.app.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCodeTest {
    private fun code(text: String) = requireNotNull(Version.parse(text)?.let(VersionCode::of)) { text }

    @Test
    fun buildUsesTheSchemeForItsVersionName() {
        val version = requireNotNull(Version.parse(BuildConfig.VERSION_NAME))
        assertEquals(VersionCode.of(version), BuildConfig.VERSION_CODE)
    }

    @Test
    fun codesRiseInVersionOrder() {
        val ordered = listOf(
            "0.1.0-alpha.1", "0.1.0-alpha.2", "0.1.0-alpha.10", "0.1.0-beta", "0.1.0-beta.2",
            "0.1.0-rc.1", "0.1.0", "0.1.1", "0.2.0", "1.0.0-rc.3", "1.0.0", "1.2.3",
        ).map(::code)
        assertEquals(ordered.sorted(), ordered)
        assertEquals(ordered.size, ordered.toSet().size)
    }

    @Test
    fun staysInsideAndroidLimits() {
        assertTrue(code("999.99.99") < 2_100_000_000)
    }

    @Test
    fun refusesVersionsItCannotOrder() {
        listOf("0.100.0", "0.0.100", "1000.0.0", "1.0.0-nightly.1", "1.0.0-beta.1.2", "1.0.0-beta.x")
            .forEach { assertNull(it, Version.parse(it)?.let(VersionCode::of)) }
    }
}
