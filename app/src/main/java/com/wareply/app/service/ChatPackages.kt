package com.wareply.app.service

/**
 * Package names that post chat notifications this app answers. WhatsApp and WhatsApp Business
 * keep their own names, and dual-app or app-cloning features rename the clone by adding a suffix
 * under the same namespace, so any name inside the com.whatsapp namespace counts as a chat app.
 */
object ChatPackages {
    private const val WHATSAPP = "com.whatsapp"
    private const val NAMESPACE = "$WHATSAPP."

    /** True when [packageName] is WhatsApp, WhatsApp Business, or a renamed clone of either. */
    fun isChat(packageName: String): Boolean =
        packageName == WHATSAPP || packageName.startsWith(NAMESPACE)
}
