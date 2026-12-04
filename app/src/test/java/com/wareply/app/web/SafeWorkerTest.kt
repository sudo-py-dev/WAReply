// A failing, slow or refused network job must always end in the fallback, never in a crash.
package com.wareply.app.web

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import org.junit.Assert.assertEquals
import org.junit.Test

class SafeWorkerTest {
    private val inline = Executor { it.run() }

    private fun result(executor: Executor, work: () -> List<String>): List<String> {
        var got: List<String>? = null
        SafeWorker(executor).run(listOf("fallback"), work) { got = it }
        return requireNotNull(got)
    }

    @Test
    fun givesTheResultOfTheWork() {
        assertEquals(listOf("answer"), result(inline) { listOf("answer") })
    }

    @Test
    fun givesTheFallbackWhenTheWorkThrowsAnything() {
        assertEquals(listOf("fallback"), result(inline) { throw IllegalArgumentException("bad header") })
        assertEquals(listOf("fallback"), result(inline) { throw IllegalStateException("odd answer") })
        assertEquals(listOf("fallback"), result(inline) { throw java.io.IOException("down") })
    }

    @Test
    fun givesTheFallbackWhenTheQueueIsFull() {
        val full = Executor { throw RejectedExecutionException() }
        assertEquals(listOf("fallback"), result(full) { listOf("answer") })
    }

    @Test
    fun runsTheWorkOnTheExecutorNotTheCaller() {
        val queued = ArrayList<Runnable>()
        var got: String? = null
        SafeWorker { queued.add(it) }.run("fallback", { "answer" }) { got = it }
        assertEquals(null, got)
        queued.single().run()
        assertEquals("answer", got)
    }
}
