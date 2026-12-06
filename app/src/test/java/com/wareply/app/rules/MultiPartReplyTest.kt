package com.wareply.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MultiPartReplyTest {
    /** An action that works for [limit] sends and then reports as cancelled. */
    private class Action(val name: String, var limit: Int) {
        val sent = ArrayList<Int>()
        fun send(part: Int): Boolean {
            if (sent.size >= limit) return false
            sent.add(part)
            return true
        }
    }

    @Test fun `a part that works keeps its action`() {
        val first = Action("first", 5)
        val parts = MultiPartReply<Action>({ a, i -> a.send(i) }, { null })
        assertEquals(first, parts.send(first, 0))
        assertEquals(first, parts.send(first, 1))
    }

    @Test fun `an action that cancels after the first send is replaced by the fresh one`() {
        val first = Action("first", 1)
        val fresh = Action("fresh", 5)
        var lookups = 0
        val parts = MultiPartReply<Action>({ a, i -> a.send(i) }, { lookups++; fresh })
        assertEquals(first, parts.send(first, 0))
        val used = parts.send(first, 1)
        assertEquals(fresh, used)
        assertEquals(listOf(1), fresh.sent)
        assertEquals(1, lookups)
        // The next part continues with the fresh action and needs no lookup.
        assertEquals(fresh, parts.send(used!!, 2))
        assertEquals(1, lookups)
    }

    @Test fun `with no fresh action the part fails so the log can say how many went out`() {
        val first = Action("first", 1)
        val parts = MultiPartReply<Action>({ a, i -> a.send(i) }, { null })
        parts.send(first, 0)
        assertNull(parts.send(first, 1))
    }

    @Test fun `a fresh action that also fails is not tried again`() {
        val first = Action("first", 1)
        val fresh = Action("fresh", 0)
        var attempts = 0
        val parts = MultiPartReply<Action>({ a, i -> attempts++; a.send(i) }, { fresh })
        parts.send(first, 0)
        attempts = 0
        assertNull(parts.send(first, 1))
        assertEquals(2, attempts)
    }

    @Test fun `the first part is never retried`() {
        val first = Action("first", 0)
        var lookups = 0
        val parts = MultiPartReply<Action>({ a, i -> a.send(i) }, { lookups++; Action("fresh", 5) })
        assertNull(parts.send(first, 0))
        assertEquals(0, lookups)
    }
}
