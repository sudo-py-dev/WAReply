// What the status card on Home says. Pure logic, so the states can be tested without a device.
package com.wareply.app.ui

/** The one-line state of the app: working, or the first thing that stops it from replying. */
internal enum class HomeStatus { OK, NO_ACCESS, DISCONNECTED, OFF }

/** Access comes first, then a listener Android never bound, then the master switch. */
internal fun homeStatus(access: Boolean, connected: Boolean, enabled: Boolean): HomeStatus = when {
    !access -> HomeStatus.NO_ACCESS

    !connected -> HomeStatus.DISCONNECTED

    !enabled -> HomeStatus.OFF

    else -> HomeStatus.OK
}

/** Only the access problems are errors; a switch the user turned off is a choice. */
internal val HomeStatus.isError: Boolean get() = this == HomeStatus.NO_ACCESS || this == HomeStatus.DISCONNECTED
