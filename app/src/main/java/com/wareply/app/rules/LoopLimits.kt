// How fast WAReply may send: a pause between replies in one chat and a cap per minute overall.
package com.wareply.app.rules

/** The user's reply limits. Out-of-range values are pulled back into range, never rejected. */
data class LoopLimits(val cooldownSeconds: Int, val perMinute: Int) {
    val cooldownMs: Long get() = cooldownSeconds * 1000L

    companion object {
        const val MIN_COOLDOWN = 1
        const val MAX_COOLDOWN = 60
        const val MIN_PER_MINUTE = 1
        const val MAX_PER_MINUTE = 60
        val DEFAULT = LoopLimits(cooldownSeconds = 5, perMinute = 20)

        fun of(cooldownSeconds: Int, perMinute: Int) = LoopLimits(
            cooldownSeconds.coerceIn(MIN_COOLDOWN, MAX_COOLDOWN),
            perMinute.coerceIn(MIN_PER_MINUTE, MAX_PER_MINUTE),
        )
    }
}
