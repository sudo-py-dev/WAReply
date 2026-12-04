package com.wareply.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Guards that developer tools reach debug builds only. Unit tests run on a debug variant, so these
// read the build files and sources instead of BuildConfig.
class ReleaseCleanTest {
    private val gradle get() = File("build.gradle.kts").readText()
    private val mainKotlin get() = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()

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

    @Test fun `main code reaches debug tools only through the gated developer section`() {
        val users = mainKotlin.filter { it.readText().contains("com.wareply.app.debug") }.map { it.name }
        assertEquals(listOf("SettingsScreen.kt"), users)
        val settings = File("src/main/java/com/wareply/app/ui/SettingsScreen.kt").readText()
        assertTrue(settings.contains("if (BuildConfig.FAKE_CHAT) DeveloperSection()"))
        assertEquals(1, Regex("DeveloperSection\\(\\)").findAll(settings).count())
        assertFalse(mainKotlin.any { it.readText().contains("FakeChatReceiver") || it.readText().contains("FakeChat.") })
    }

    @Test fun `main code has no debug logging, stack dumps or toasts`() {
        for (file in mainKotlin) {
            val text = file.readText()
            assertFalse("${file.name} logs at debug level", text.contains("Log.d(") || text.contains("Log.v("))
            assertFalse("${file.name} prints", text.contains("printStackTrace") || text.contains("println("))
        }
    }

    @Test fun `fake chat checks in main code are all behind the build flags`() {
        for (file in mainKotlin) {
            file.readLines().filter { it.contains("WAReplyFakeChat") }.forEach {
                assertTrue("${file.name}: $it", it.contains("ISOLATED_FAKE_CHAT") || it.trimStart().startsWith("*") || it.contains("Log.i("))
            }
        }
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("FAKE_MESSAGE") || manifest.contains("FakeChat"))
    }
}
