// A waiting reply keeps the CPU running until it is due, and a shorter wait never cuts a longer one short.
package com.wareply.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AwakeWindowTest {
    @Test fun `a wait opens a window that ends after the reply is due`() {
        assertEquals(1_000L + 60_000L + AwakeWindow.MARGIN_MS, AwakeWindow.extend(currentEnd = 0L, now = 1_000L, waitMillis = 60_000L))
    }

    @Test fun `a wait that ends sooner leaves the longer window alone`() {
        val long = requireNotNull(AwakeWindow.extend(0L, 0L, 300_000L))
        assertNull(AwakeWindow.extend(long, 10_000L, 5_000L))
    }

    @Test fun `a wait that ends later extends the window`() {
        val short = requireNotNull(AwakeWindow.extend(0L, 0L, 5_000L))
        assertEquals(4_000L + 60_000L + AwakeWindow.MARGIN_MS, AwakeWindow.extend(short, 4_000L, 60_000L))
    }

    @Test fun `no wait needs no window`() {
        assertNull(AwakeWindow.extend(0L, 1_000L, 0L))
        assertNull(AwakeWindow.extend(0L, 1_000L, -5L))
    }

    @Test fun `a window never lasts longer than the cap`() {
        assertEquals(AwakeWindow.MAX_MS + AwakeWindow.MARGIN_MS, AwakeWindow.extend(0L, 0L, Long.MAX_VALUE / 2))
    }
}
