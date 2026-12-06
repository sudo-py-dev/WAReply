// Runs the slow network part of a reply off the listener thread. A failure of any kind, or a full
// queue, gives the fallback, so a bad answer from a server can never crash the app or stop a reply.
package com.wareply.app.web

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class SafeWorker(private val executor: Executor = shared) {
    /** Calls [work] in the background and then [done] with its result, or with [fallback] when it fails. */
    fun <T> run(fallback: T, work: () -> T, done: (T) -> Unit) {
        try {
            executor.execute { done(guard(fallback, work)) }
        } catch (_: RejectedExecutionException) {
            done(fallback)
        }
    }

    companion object {
        /** The result of [work], or [fallback] when it throws anything an app can recover from. */
        fun <T> guard(fallback: T, work: () -> T): T =
            try {
                work()
            } catch (_: InterruptedException) {
                // Keep the interrupt visible to the pool thread, and still answer with the fallback.
                Thread.currentThread().interrupt()
                fallback
            } catch (_: Exception) {
                fallback
            }

        private const val THREADS = 2
        private const val QUEUE = 16

        private val shared: Executor by lazy { pool("WAReply network", THREADS, QUEUE) }

        /**
         * A pool of [threads] daemon threads that end when idle. Work beyond [queue] waiting tasks is
         * refused at once, so [run] answers with the fallback instead of waiting behind it.
         */
        fun pool(name: String, threads: Int, queue: Int): Executor =
            ThreadPoolExecutor(
                threads, threads, 30L, TimeUnit.SECONDS, ArrayBlockingQueue(queue),
                { task -> Thread(task, name).apply { isDaemon = true } },
                ThreadPoolExecutor.AbortPolicy(),
            ).apply { allowCoreThreadTimeOut(true) }
    }
}
