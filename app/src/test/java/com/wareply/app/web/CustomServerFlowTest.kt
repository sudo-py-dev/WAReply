package com.wareply.app.web

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.net.URL

// The whole custom server path on a real local server: the payload the app builds, the headers it
// sends, and how it reads each kind of answer. Only the https check is skipped, because the
// local server is plain http; that check is covered in HttpsOnlyTest.
class CustomServerFlowTest {
    private lateinit var server: HttpServer
    private fun target(path: String) = URL("http://127.0.0.1:${server.address.port}$path")

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = java.util.concurrent.Executors.newCachedThreadPool()
        server.start()
    }

    @After fun stop() = server.stop(0)

    private fun route(path: String, handler: (HttpExchange) -> Unit) {
        server.createContext(path) { ex -> try { handler(ex) } finally { ex.close() } }
    }

    private fun send(ex: HttpExchange, code: Int, body: String = "", vararg extra: Pair<String, String>) {
        val bytes = body.toByteArray()
        ex.responseHeaders.add("Content-Type", "application/json")
        extra.forEach { (k, v) -> ex.responseHeaders.add(k, v) }
        ex.sendResponseHeaders(code, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) ex.responseBody.use { it.write(bytes) }
    }

    private fun ask(path: String, headers: String = "") =
        WebClient.answerFrom(
            target(path),
            WebReply.payload("Are you open?", "Dana", null, "+972500000000", 1_765_000_000_000L, "Hours"),
            WebReply.headers(headers).orEmpty(),
        )

    @Test fun `the server gets a POST with the documented fields and the token header`() {
        var method = ""
        var type: String? = null
        var token: String? = null
        var body = ""
        route("/hook") { ex ->
            method = ex.requestMethod
            type = ex.requestHeaders.getFirst("Content-Type")
            token = ex.requestHeaders.getFirst("Authorization")
            body = String(ex.requestBody.readBytes(), Charsets.UTF_8)
            send(ex, 200, "{\"reply\":\"ok\"}")
        }
        val answer = ask("/hook", "Authorization: Bearer s3cret")
        assertEquals(listOf("ok"), answer.replies)
        assertEquals("POST", method)
        assertEquals("application/json; charset=utf-8", type)
        assertEquals("Bearer s3cret", token)
        val json = Json.parseToJsonElement(body).jsonObject
        assertEquals("Are you open?", json["message"]!!.jsonPrimitive.content)
        assertEquals("Dana", json["sender"]!!.jsonPrimitive.content)
        assertEquals("", json["group"]!!.jsonPrimitive.content)
        assertEquals(false, json["isGroup"]!!.jsonPrimitive.boolean)
        assertEquals("+972500000000", json["number"]!!.jsonPrimitive.content)
        assertEquals("Hours", json["rule"]!!.jsonPrimitive.content)
        assertEquals("1765000000000", json["time"]!!.jsonPrimitive.content)
    }

    @Test fun `a group message is marked as a group`() {
        var body = ""
        route("/g") { ex ->
            body = String(ex.requestBody.readBytes())
            send(ex, 200, "{\"reply\":\"x\"}")
        }
        WebClient.answerFrom(target("/g"), WebReply.payload("hi", "Dana", "Team", null, 1L, "R"), emptyList())
        val json = Json.parseToJsonElement(body).jsonObject
        assertEquals(true, json["isGroup"]!!.jsonPrimitive.boolean)
        assertEquals("Team", json["group"]!!.jsonPrimitive.content)
    }

    @Test fun `one reply, several replies and object replies are all read`() {
        route("/one") { send(it, 200, "{\"reply\":\"a\"}") }
        route("/many") { send(it, 200, "{\"replies\":[\"a\",\"b\"]}") }
        route("/obj") { send(it, 200, "{\"replies\":[{\"message\":\"a\"},{\"reply\":\"b\"}]}") }
        assertEquals(listOf("a"), ask("/one").replies)
        assertEquals(listOf("a", "b"), ask("/many").replies)
        assertEquals(listOf("a", "b"), ask("/obj").replies)
    }

    @Test fun `no more than five replies are used`() {
        route("/six") { send(it, 200, "{\"replies\":[\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"]}") }
        assertEquals(listOf("1", "2", "3", "4", "5"), ask("/six").replies)
    }

    @Test fun `only a 200 answer is used`() {
        route("/created") { send(it, 201, "{\"reply\":\"no\"}") }
        route("/error") { send(it, 500, "{\"reply\":\"no\"}") }
        route("/denied") { send(it, 401, "{\"reply\":\"no\"}") }
        assertTrue(ask("/created").replies.isEmpty())
        assertEquals(500, ask("/error").code)
        assertTrue(ask("/error").replies.isEmpty())
        assertEquals(401, ask("/denied").code)
        assertTrue(ask("/denied").replies.isEmpty())
    }

    @Test fun `a redirect is not followed`() {
        var hit = false
        route("/final") { hit = true; send(it, 200, "{\"reply\":\"leaked\"}") }
        route("/moved") { send(it, 302, "", "Location" to target("/final").toString()) }
        val answer = ask("/moved")
        assertEquals(302, answer.code)
        assertTrue(answer.replies.isEmpty())
        assertTrue("the redirect target was never called", !hit)
    }

    @Test fun `junk answers give no reply`() {
        route("/text") { send(it, 200, "hello") }
        route("/list") { send(it, 200, "[\"a\"]") }
        route("/empty") { send(it, 200, "{\"reply\":\"   \"}") }
        route("/number") { send(it, 200, "{\"reply\":5}") }
        listOf("/text", "/list", "/empty", "/number").forEach { assertTrue(it, ask(it).replies.isEmpty()) }
    }

    @Test fun `an answer over 16 KB is dropped`() {
        route("/big") { send(it, 200, "{\"reply\":\"" + "a".repeat(WebReply.MAX_RESPONSE_BYTES) + "\"}") }
        assertTrue(ask("/big").replies.isEmpty())
    }

    @Test fun `a long reply is cut to the reply limit`() {
        route("/long") { send(it, 200, "{\"reply\":\"" + "a".repeat(5000) + "\"}") }
        assertEquals(com.wareply.app.rules.Rule.MAX_REPLY, ask("/long").replies.single().length)
    }

    @Test fun `a server that never answers gives nothing, and the rule's own replies are used`() {
        val release = java.util.concurrent.CountDownLatch(1)
        route("/hang") { release.await(HttpCore.READ_MS * 2L, java.util.concurrent.TimeUnit.MILLISECONDS) }
        val started = System.nanoTime()
        val answer = ask("/hang")
        release.countDown()
        val seconds = (System.nanoTime() - started) / 1_000_000_000
        assertNull(answer.code)
        assertTrue(answer.replies.isEmpty())
        assertTrue("gave up in time: $seconds s", seconds <= HttpCore.TOTAL_MS / 1000)
        assertEquals(listOf("written"), WebReply.choose(answer.replies, listOf("written")))
    }

    @Test fun `a closed port gives nothing`() {
        val dead = URL("http://127.0.0.1:1/")
        assertTrue(WebClient.answerFrom(dead, "{}", emptyList()).replies.isEmpty())
    }

    @Test fun `a good answer wins over the written replies`() {
        route("/ok") { send(it, 200, "{\"reply\":\"live\"}") }
        assertEquals(listOf("live"), WebReply.choose(ask("/ok").replies, listOf("written")))
    }
}
