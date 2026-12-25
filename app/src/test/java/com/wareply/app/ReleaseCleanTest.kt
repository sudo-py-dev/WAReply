package com.wareply.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// Guards that developer tools reach debug builds only. Unit tests run on a debug variant, so these
// read the build files instead of BuildConfig.
class ReleaseCleanTest {
    private val gradle get() = File("build.gradle.kts").readText()

    private fun block(name: String): String {
        val start = gradle.indexOf("        $name {")
        assertTrue("missing $name build type", start >= 0)
        return gradle.substring(start).substringBefore("\n        }\n")
    }

    @Test fun `only the debug build type turns the fake chat on`() {
        assertTrue(block("debug").contains("\"FAKE_CHAT\", \"true\""))
        assertTrue(block("release").contains("\"FAKE_CHAT\", \"false\""))
        assertEquals(1, Regex("\"FAKE_CHAT\", \"true\"").findAll(gradle).count())
        assertEquals(1, Regex("\"ISOLATED_FAKE_CHAT\", \"true\"").findAll(gradle).count())
        assertTrue(block("debug").contains("\"ISOLATED_FAKE_CHAT\", \"true\""))
        assertTrue(gradle.contains("buildConfigField(\"boolean\", \"ISOLATED_FAKE_CHAT\", \"false\")"))
    }

    @Test fun `release is not debuggable`() {
        assertFalse(block("release").contains("isDebuggable = true"))
        assertFalse(File("src/main/AndroidManifest.xml").readText().contains("android:debuggable"))
    }

    @Test fun `developer tools live only in the debug source set`() {
        val debug = File("src/debug/java").walkTopDown().filter { it.isFile }.map { it.name }.toSet()
        assertEquals(setOf("DeveloperSection.kt", "FakeChat.kt"), debug)
        // Release has only an empty stand-in for the developer section.
        val release = File("src/release").walkTopDown().filter { it.isFile }.toList()
        assertEquals(listOf("DeveloperSection.kt"), release.map { it.name })
        assertTrue(release.single().readText().contains("fun DeveloperSection() = Unit"))
    }

    @Test fun `the released manifest has no fake chat receiver`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("FAKE_MESSAGE") || manifest.contains("FakeChat"))
    }
}
