package com.wareply.app.service

/**
 * Package names that post chat notifications this app answers. WhatsApp and WhatsApp Business
 * keep their own names, and dual-app or app-cloning features rename the clone by adding a suffix
 * under the same namespace, so any name inside the com.whatsapp namespace counts as a chat app.
 */
object ChatPackages {
    internal const val WHATSAPP = "com.whatsapp"
    internal const val BUSINESS = "com.whatsapp.w4b"
    private const val NAMESPACE = "$WHATSAPP."

    /** Which kind of chat app a package is. */
    enum class Kind { WHATSAPP, BUSINESS, CLONE }

    /** The user's choice of which chat apps get replies. Everything is on by default. */
    data class Sources(val whatsapp: Boolean = true, val business: Boolean = true, val clones: Boolean = true) {
        fun allows(kind: Kind): Boolean = when (kind) {
            Kind.WHATSAPP -> whatsapp
            Kind.BUSINESS -> business
            Kind.CLONE -> clones
        }

        val enabledCount: Int get() = listOf(whatsapp, business, clones).count { it }

        /** Stored as three characters, 1 or 0, so a damaged value can only fall back to the default. */
        fun encode(): String = listOf(whatsapp, business, clones).joinToString("") { if (it) "1" else "0" }

        companion object {
            val DEFAULT = Sources()

            fun decode(raw: String?): Sources {
                if (raw == null || raw.length != 3 || raw.any { it != '0' && it != '1' }) return DEFAULT
                return Sources(raw[0] == '1', raw[1] == '1', raw[2] == '1')
            }
        }
    }

    /** The kind of [packageName], or null when it is not a chat app. */
    fun kind(packageName: String): Kind? = when {
        packageName == WHATSAPP -> Kind.WHATSAPP
        packageName == BUSINESS -> Kind.BUSINESS
        packageName.startsWith(NAMESPACE) -> Kind.CLONE
        else -> null
    }

    /** True when [packageName] is a chat app the user allowed in [sources]. */
    fun isAllowed(packageName: String, sources: Sources): Boolean =
        kind(packageName)?.let(sources::allows) ?: false

    /** True when a message from [packageName] may be answered. [fakeChat] is the debug fake chat's package, null in release builds. */
    fun isAnswered(packageName: String, fakeChat: String?, fakeOnly: Boolean, sources: Sources): Boolean =
        packageName == fakeChat || (!fakeOnly && isAllowed(packageName, sources))
}
