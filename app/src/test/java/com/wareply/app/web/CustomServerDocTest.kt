package com.wareply.app.web

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The server guide shows real examples, so they must keep matching what the app sends and reads. */
class CustomServerDocTest {
    private val doc = File("../docs/custom-server.md").readText()
    private val blocks = Regex("```json\\n(.*?)```", RegexOption.DOT_MATCHES_ALL).findAll(doc).map { it.groupValues[1].trim() }.toList()

    @Test fun `the request example has exactly the fields the app sends`() {
        val sent = Json.parseToJsonElement(WebReply.payload("Hi", "Dana", null, "+972500000000", 1L, "Rule")).jsonObject.keys
        assertEquals(sent, Json.parseToJsonElement(blocks[0]).jsonObject.keys)
        sent.forEach { assertTrue("$it is explained", doc.contains("| `$it` |")) }
    }

    @Test fun `the answer examples are read as documented`() {
        assertEquals(listOf("We are open until 6 pm."), WebReply.parse(blocks[1]))
        assertEquals(listOf("We are open until 6 pm.", "See you soon!"), WebReply.parse(blocks[2]))
    }

    @Test fun `the documented limits match the code`() {
        assertTrue(doc.contains("up to ${com.wareply.app.rules.Rule.MAX_MESSAGE} characters"))
        assertTrue(doc.contains("cut to ${com.wareply.app.rules.Rule.MAX_REPLY} characters"))
        assertTrue(doc.contains("at most ${com.wareply.app.rules.Rule.MAX_REPLIES} are used"))
        assertTrue(doc.contains("${WebReply.MAX_RESPONSE_BYTES / 1024} KB"))
        assertTrue(doc.contains("${HttpCore.CONNECT_MS / 1000} seconds to connect"))
        assertTrue(doc.contains("${HttpCore.TOTAL_MS / 1000} seconds in total"))
    }
}
