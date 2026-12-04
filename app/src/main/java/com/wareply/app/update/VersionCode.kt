// The Android version code for a version name. The build derives it the same way.
package com.wareply.app.update

object VersionCode {
    private const val RELEASE = 99
    private const val MAX_NUMBER = 32
    private val stages = mapOf("alpha" to 0, "beta" to 33, "rc" to 66)

    /**
     * major * 1000000 + minor * 10000 + patch * 100 + stage. A release ranks above its own
     * pre-releases. Null for a version this scheme cannot order, such as a minor above 99.
     */
    fun of(version: Version): Int? {
        if (version.major > 999 || version.minor > 99 || version.patch > 99) return null
        val stage = if (version.pre.isEmpty()) {
            RELEASE
        } else {
            val base = stages[version.pre[0]] ?: return null
            if (version.pre.size > 2) return null
            val number = version.pre.getOrNull(1)?.let { it.toIntOrNull() ?: return null } ?: 0
            if (number !in 0..99) return null
            base + number.coerceAtMost(MAX_NUMBER)
        }
        return version.major * 1_000_000 + version.minor * 10_000 + version.patch * 100 + stage
    }
}
