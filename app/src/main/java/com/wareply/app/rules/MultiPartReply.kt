// Sends one part of a reply made of several messages, retrying once with a fresh action if the chat app withdrew the old one.
package com.wareply.app.rules

/**
 * [attempt] hands part number `index` to the chat app with an action and says whether it worked. [fresh] looks up the
 * chat's current action, because the chat app often replaces its notification, which cancels the old action.
 */
class MultiPartReply<A : Any>(
    private val attempt: (A, Int) -> Boolean,
    private val fresh: () -> A?,
    private val allowed: () -> Boolean = { true },
) {
    /**
     * Sends part [index] with [action]. Returns the action that worked, which the next part should use, or null when the
     * part could not be sent. The first part is never retried: nothing was sent yet, so the reply is simply dropped. A later
     * part gets one retry with a fresh action.
     */
    fun send(action: A, index: Int): A? {
        if (!allowed()) return null
        if (attempt(action, index)) return action
        if (index == 0 || !allowed()) return null
        val replacement = fresh() ?: return null
        return replacement.takeIf { allowed() && attempt(it, index) }
    }
}
