package com.wareply.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestTimesTest {
    @Test fun `a message counts as new only once`() {
        val times = LatestTimes()
        assertTrue(times.isNew("chat", 5L))
        times.remember("chat", 5L)
        assertFalse(times.isNew("chat", 5L))
        assertFalse(times.isNew("chat", 4L))
        assertTrue(times.isNew("chat", 6L))
        assertTrue(times.isNew("other", 5L))
    }

    @Test fun `the oldest key is forgotten when the list is full`() {
        val times = LatestTimes(limit = 2)
        listOf("a", "b", "c").forEach { times.remember(it, 5L) }
        assertTrue(times.isNew("a", 5L))
        assertFalse(times.isNew("b", 5L))
        assertFalse(times.isNew("c", 5L))
    }
}
