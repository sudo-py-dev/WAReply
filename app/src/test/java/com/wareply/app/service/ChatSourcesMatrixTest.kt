// Every on/off combination of the three WhatsApp app switches behaves as the settings screen says.
package com.wareply.app.service

import com.wareply.app.service.ChatPackages.Sources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSourcesMatrixTest {
    private val packages = mapOf(
        "com.whatsapp" to Sources::whatsapp,
        "com.whatsapp.w4b" to Sources::business,
        "com.whatsapp.dual" to Sources::clones,
    )

    private val all = (0 until 8).map { Sources(it and 1 != 0, it and 2 != 0, it and 4 != 0) }

    @Test fun `each combination allows exactly the apps that are on`() {
        all.forEach { sources ->
            packages.forEach { (name, flag) ->
                assertEquals("$name with ${sources.encode()}", flag(sources), ChatPackages.isAllowed(name, sources))
            }
        }
    }

    @Test fun `each combination survives storing and reading`() {
        all.forEach { assertEquals(it, Sources.decode(it.encode())) }
        assertEquals(8, all.map { it.encode() }.toSet().size)
    }

    @Test fun `the count matches the number of switches that are on`() {
        all.forEach { assertEquals(listOf(it.whatsapp, it.business, it.clones).count { on -> on }, it.enabledCount) }
        assertEquals(3, Sources.DEFAULT.enabledCount)
        assertEquals(0, Sources(false, false, false).enabledCount)
    }

    @Test fun `odd stored values fall back to everything on`() {
        listOf("", "1", "11", "1111", "10a", " 11", "1 1", "２１1", "true").forEach {
            assertEquals("'$it'", Sources.DEFAULT, Sources.decode(it))
        }
        assertEquals(Sources.DEFAULT, Sources.decode(null))
    }

    @Test fun `apps that are not chat apps are never allowed`() {
        all.forEach { sources ->
            listOf("", "com.example", "com.whatsappx", "COM.WHATSAPP", "com.whatsapp ").forEach {
                assertFalse("$it with ${sources.encode()}", ChatPackages.isAllowed(it, sources))
            }
        }
        assertTrue(ChatPackages.isAllowed("com.whatsapp", Sources.DEFAULT))
    }
}
