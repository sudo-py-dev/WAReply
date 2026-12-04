package com.wareply.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
