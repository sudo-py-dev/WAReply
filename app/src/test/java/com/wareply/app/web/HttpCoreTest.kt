package com.wareply.app.web

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.InetSocketAddress
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

// A real local server, so timeouts, status codes, redirects and big bodies are exercised for real.
// The server is plain http on 127.0.0.1 and is called through HttpCore directly; the https-only
// check lives in WebReply.validUrl and is tested in HttpsOnlyTest.
class HttpCoreTest {
    private lateinit var server: HttpServer
    private val port get() = server.address.port
    private fun url(path: String) = URL("http://127.0.0.1:$port$path")

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = java.util.concurrent.Executors.newCachedThreadPool()
        server.start()
    }

    @After fun stop() = server.stop(0)

    private fun route(path: String, handler: (HttpExchange) -> Unit) {
        server.createContext(path) { ex -> try { handler(ex) } finally { ex.close() } }
    }

    private fun reply(ex: HttpExchange, code: Int, body: ByteArray = ByteArray(0), type: String? = null, vararg extra: Pair<String, String>) {
        type?.let { ex.responseHeaders.add("Content-Type", it) }
        extra.forEach { (k, v) -> ex.responseHeaders.add(k, v) }
        ex.sendResponseHeaders(code, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) ex.responseBody.use { it.write(body) }
    }

    @Test fun `a good answer comes back whole`() {
        route("/ok") { reply(it, 200, "{\"reply\":\"hi\"}".toByteArray(), "application/json") }
        val result = HttpCore.exchange(url("/ok"), "{}".toByteArray())
        assertEquals(200, result.code)
        assertEquals("{\"reply\":\"hi\"}", String(result.body!!))
    }

    @Test fun `the request body and headers reach the server`() {
        var seen = ""
        var token: String? = null
        route("/echo") { ex ->
            seen = String(ex.requestBody.readBytes())
            token = ex.requestHeaders.getFirst("X-Token")
            reply(ex, 200, "ok".toByteArray())
        }
        HttpCore.exchange(url("/echo"), "{\"a\":1}".toByteArray(), listOf("X-Token" to "abc"))
        assertEquals("{\"a\":1}", seen)
        assertEquals("abc", token)
    }

    @Test fun `server errors give a code and no body`() {
        route("/e500") { reply(it, 500, "oops".toByteArray()) }
        val result = HttpCore.exchange(url("/e500"), "{}".toByteArray())
        assertEquals(500, result.code)
        assertNull(result.body)
    }

    @Test fun `a redirect is reported and never followed`() {
        var hit = false
        route("/target") { hit = true; reply(it, 200, "x".toByteArray()) }
        route("/go") { reply(it, 302, ByteArray(0), null, "Location" to "http://127.0.0.1:$port/target") }
        val result = HttpCore.exchange(url("/go"), null)
        assertEquals(302, result.code)
        assertEquals("http://127.0.0.1:$port/target", result.location)
        assertTrue(!hit)
    }

    @Test fun `a body over the limit is dropped`() {
        route("/big") { reply(it, 200, ByteArray(5000) { 'a'.code.toByte() }) }
        val result = HttpCore.exchange(url("/big"), null, maxBytes = 1000)
        assertEquals(200, result.code)
        assertNull(result.body)
    }

    @Test fun `a redirect cannot forward a credentialed post`() {
        val reachedTarget = AtomicBoolean()
        val received = AtomicReference<Triple<String, String?, String>>()
        val payload = """{"message":"sample"}"""
        val token = "Bearer synthetic-token"
        route("/other") {
            reachedTarget.set(true)
            reply(it, 200)
        }
        route("/post") {
            val body = it.requestBody.bufferedReader(Charsets.UTF_8).use { reader -> reader.readText() }
            received.set(Triple(it.requestMethod, it.requestHeaders.getFirst("Authorization"), body))
            reply(it, 307, ByteArray(0), null, "Location" to "http://127.0.0.1:$port/other")
        }
        val result = HttpCore.exchange(
            url("/post"),
            payload.toByteArray(),
            listOf("Authorization" to token),
        )
        assertEquals(Triple("POST", token, payload), received.get())
        assertEquals(307, result.code)
        assertNull(result.body)
        assertTrue(!reachedTarget.get())
    }

    @Test fun `a server that never answers times out into no code`() {
        route("/hang") { Thread.sleep(3000) }
        val result = HttpCore.exchange(url("/hang"), null, readMs = 300)
        assertNull(result.code)
    }

    @Test fun `a revoked request stops before the message is posted`() {
        val received = AtomicBoolean()
        route("/revoked") {
            received.set(true)
            reply(it, 204)
        }
        val result = HttpCore.exchange(url("/revoked"), "synthetic message".toByteArray(), allowed = { false })
        assertNull(result.code)
        assertTrue(!received.get())
    }

    @Test fun `the total deadline covers waiting for response headers`() {
        val release = CountDownLatch(1)
        route("/slow-headers") { ex ->
            release.await(2, TimeUnit.SECONDS)
            reply(ex, 204)
        }
        try {
            val result = HttpCore.exchange(url("/slow-headers"), null, readMs = 5000, totalMs = 250)
            assertNull(result.code)
        } finally {
            release.countDown()
        }
    }

    @Test fun `a server that drips bytes hits the total limit`() {
        route("/drip") { ex ->
            ex.sendResponseHeaders(200, 0)
            ex.responseBody.use { out ->
                repeat(40) { out.write('a'.code); out.flush(); Thread.sleep(50) }
            }
        }
        val result = HttpCore.exchange(url("/drip"), null, readMs = 2000, totalMs = 400)
        assertEquals(200, result.code)
        assertNull(result.body)
    }

    @Test fun `a closed port is no code, not a crash`() {
        val dead = URL("http://127.0.0.1:1/x")
        assertNull(HttpCore.exchange(dead, null).code)
    }

    @Test fun `an unknown host is no code, not a crash`() {
        assertNull(HttpCore.exchange(URL("http://no-such-host.invalid/x"), null).code)
    }

    @Test fun `the charset the server names is used`() {
        val latin = "caf\u00e9".toByteArray(Charsets.ISO_8859_1)
        assertEquals("caf\u00e9", HttpCore.decode(latin, "text/plain; charset=ISO-8859-1"))
        assertEquals("caf\u00e9", HttpCore.decode("caf\u00e9".toByteArray(), "text/plain; charset=\"utf-8\""))
        assertEquals("hi", HttpCore.decode("hi".toByteArray(), "text/plain; charset=made-up"))
        assertEquals("hi", HttpCore.decode("hi".toByteArray(), null))
        assertEquals("hi", HttpCore.decode("\uFEFFhi".toByteArray(), "application/json"))
    }

    @Test fun `bounded reading stops at the limit`() {
        assertArrayEquals(ByteArray(10), HttpCore.readBounded(ByteArrayInputStream(ByteArray(10)), 10))
        assertNull(HttpCore.readBounded(ByteArrayInputStream(ByteArray(11)), 10))
        assertNotNull(HttpCore.readBounded(ByteArrayInputStream(ByteArray(0)), 10))
    }

    @Test fun `a test call tells failures apart`() {
        assertEquals(WebReply.Check.OFFLINE, WebReply.diagnose(null, emptyList()))
        assertEquals(WebReply.Check.REJECTED, WebReply.diagnose(401, emptyList()))
        assertEquals(WebReply.Check.REJECTED, WebReply.diagnose(403, emptyList()))
        assertEquals(WebReply.Check.NOT_FOUND, WebReply.diagnose(404, emptyList()))
        assertEquals(WebReply.Check.LIMIT, WebReply.diagnose(429, emptyList()))
        assertEquals(WebReply.Check.SERVER, WebReply.diagnose(503, emptyList()))
        assertEquals(WebReply.Check.NO_ANSWER, WebReply.diagnose(200, emptyList()))
        assertEquals(WebReply.Check.OK, WebReply.diagnose(200, listOf("hi")))
    }
}
