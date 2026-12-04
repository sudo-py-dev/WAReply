// The app-wide checks that run before any rule: the never-reply list and the opt-out words.
package com.wareply.app.rules

enum class AppFilter { NEVER_REPLY, STOP, RESUME }

object AppFilters {
    /** Which app-wide check catches [body], in the order the reply service applies them. */
    fun check(neverReply: String, stopWord: String, resumeWord: String, body: String): AppFilter? {
        if (NeverReply.matches(NeverReply.parse(neverReply), body)) return AppFilter.NEVER_REPLY
        return when (OptOut.command(stopWord, resumeWord, body)) {
            OptCommand.STOP -> AppFilter.STOP
            OptCommand.RESUME -> AppFilter.RESUME
            null -> null
        }
    }
}
