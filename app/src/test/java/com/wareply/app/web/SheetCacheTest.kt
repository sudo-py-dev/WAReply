package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

class SheetCacheTest {
    @Test fun `failed downloads have a bounded retry cache`() {
        answer = ""
        val cache = cache()
        repeat(SheetCache.MAX_SHEETS + 1) { cache.rows("u$it") }
        cache.rows("u${SheetCache.MAX_SHEETS}")
        assertEquals(SheetCache.MAX_SHEETS + 1, calls)
        cache.rows("u0")
        assertEquals(SheetCache.MAX_SHEETS + 2, calls)
    }
    private var now = 0L
    private var calls = 0
    private var answer = "price,Our prices are online"

    private fun cache() = SheetCache({ now }) { calls++; answer }

    @Test fun `fresh rows are not downloaded again`() {
        val cache = cache()
        assertEquals("price", cache.rows("u").single().keyword)
        now += SheetReply.CACHE_MS - 1
        cache.rows("u")
        assertEquals(1, calls)
    }

    @Test fun `old rows are refreshed`() {
        val cache = cache()
        cache.rows("u")
        now += SheetReply.CACHE_MS
        answer = "hours,We open at 9"
        assertEquals("hours", cache.rows("u").single().keyword)
        assertEquals(2, calls)
    }

    @Test fun `an invalid refresh keeps the old rows and reports failing`() {
        val cache = cache()
        cache.rows("u")
        now += SheetReply.CACHE_MS
        answer = "not a keyword sheet"
        assertEquals("price", cache.rows("u").single().keyword)
        assertTrue(cache.failing("u"))
        now += SheetCache.RETRY_AFTER_FAILURE_MS - 1
        assertEquals("no second try during the pause", 2, calls)
        now += 1
        answer = "new,Fresh"
        assertEquals("new", cache.rows("u").single().keyword)
        assertEquals(false, cache.failing("u"))
    }

    @Test fun `a failed refresh keeps the old rows and backs off`() {
        val cache = cache()
        cache.rows("u")
        now += SheetReply.CACHE_MS
        answer = ""
        assertEquals("price", cache.rows("u").single().keyword)
        assertEquals(2, calls)
        now += SheetCache.RETRY_AFTER_FAILURE_MS - 1
        assertEquals("price", cache.rows("u").single().keyword)
        assertEquals("no second try during the pause", 2, calls)
        now += 1
        answer = "new,Fresh"
        assertEquals("new", cache.rows("u").single().keyword)
        assertEquals(3, calls)
    }

    @Test fun `with nothing cached a failure gives no rows and also backs off`() {
        answer = ""
        val cache = cache()
        assertTrue(cache.rows("u").isEmpty())
        assertTrue(cache.rows("u").isEmpty())
        assertEquals(1, calls)
    }

    @Test fun `sheets are kept apart and the cache stays small`() {
        val cache = cache()
        repeat(SheetCache.MAX_SHEETS + 5) { cache.rows("u$it") }
        assertEquals(SheetCache.MAX_SHEETS + 5, calls)
        cache.rows("u0")
        assertEquals("the oldest was dropped", SheetCache.MAX_SHEETS + 6, calls)
    }

    @Test fun `parallel callers share a download or failure backoff for the same sheet`() {
        val workers = Executors.newFixedThreadPool(4)
        try {
            for (response in listOf("price,Ten", "")) {
                val downloads = AtomicInteger()
                val cache = SheetCache({ 0L }) {
                    downloads.incrementAndGet()
                    response
                }
                val ready = CountDownLatch(4)
                val start = CountDownLatch(1)
                val results = List(4) {
                    workers.submit<List<SheetReply.Row>> {
                        ready.countDown()
                        check(start.await(5, TimeUnit.SECONDS))
                        cache.rows("shared-sheet")
                    }
                }
                assertTrue(ready.await(5, TimeUnit.SECONDS))
                start.countDown()
                val expected = if (response.isEmpty()) emptyList() else listOf(SheetReply.Row("price", "Ten"))
                results.forEach { assertEquals(expected, it.get(5, TimeUnit.SECONDS)) }
                assertEquals(1, downloads.get())
            }
        } finally {
            workers.shutdownNow()
        }
    }

    @Test fun `a slow download of one sheet does not hold back cached rows of another`() {
        val slowStarted = CountDownLatch(1)
        val releaseSlow = CountDownLatch(1)
        val cache = SheetCache({ 0L }) { url ->
            if (url == "slow") {
                slowStarted.countDown()
                releaseSlow.await(10, TimeUnit.SECONDS)
            }
            "price,Ten"
        }
        assertEquals("price", cache.rows("fast").single().keyword)
        val workers = Executors.newFixedThreadPool(2)
        try {
            val slow = workers.submit<List<SheetReply.Row>> { cache.rows("slow") }
            assertTrue(slowStarted.await(5, TimeUnit.SECONDS))
            val fast = workers.submit<List<SheetReply.Row>> { cache.rows("fast") }
            val rows = try {
                fast.get(1, TimeUnit.SECONDS)
            } catch (_: TimeoutException) {
                null
            }
            releaseSlow.countDown()
            slow.get(5, TimeUnit.SECONDS)
            assertEquals("waited on another sheet's download", listOf(SheetReply.Row("price", "Ten")), rows)
        } finally {
            releaseSlow.countDown()
            workers.shutdownNow()
        }
    }

    @Test fun `a sheet being downloaded keeps its lock while many other sheets come and go`() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val slowCalls = AtomicInteger()
        val slow = SheetCache({ now }) { url ->
            if (url == "slow") {
                slowCalls.incrementAndGet()
                started.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
            "price,Ten"
        }
        val workers = Executors.newFixedThreadPool(2)
        try {
            val first = workers.submit { slow.rows("slow") }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            repeat(SheetCache.MAX_SHEETS * 2) { slow.rows("other$it") }
            val second = workers.submit { slow.rows("slow") }
            Thread.sleep(100)
            release.countDown()
            first.get(5, TimeUnit.SECONDS)
            second.get(5, TimeUnit.SECONDS)
            assertEquals("one download shared by both callers", 1, slowCalls.get())
        } finally {
            release.countDown()
            workers.shutdownNow()
        }
    }
}
