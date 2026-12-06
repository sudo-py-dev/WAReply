// What kind of id a chat app gave a chat, without the id itself. Used for a debug log line only.
package com.wareply.app.rules

object ChatIdShape {
    /**
     * A short label for the shape of [id]: "phone-jid" (digits at the phone domain), "lid" (a hidden-number id), "group-jid",
     * or "other". The id is never part of the label. A chat that is seen with a phone id once and a lid later is two keys, so it
     * can be migrated twice; its history is then split between them.
     */
    fun of(id: String): String {
        val at = id.lastIndexOf('@')
        if (at < 0) return OTHER
        val local = id.substring(0, at)
        return when (id.substring(at + 1)) {
            "s.whatsapp.net" -> if (local.isNotEmpty() && local.all { it.isDigit() }) PHONE else OTHER
            "lid" -> HIDDEN
            "g.us" -> GROUP
            else -> OTHER
        }
    }

    const val PHONE = "phone-jid"
    const val HIDDEN = "lid"
    const val GROUP = "group-jid"
    const val OTHER = "other"
}
