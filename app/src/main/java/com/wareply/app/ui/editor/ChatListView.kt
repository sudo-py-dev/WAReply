// Which entries of a rule's chat list are on screen, and the avatar letter for each.
package com.wareply.app.ui.editor

internal object ChatListView {
    /** Rows shown before "Show all"; a list can hold 50. */
    const val PREVIEW = 5

    /** Newest first. A query filters the whole list; otherwise only the preview shows until [showAll]. */
    fun visible(names: List<String>, query: String, showAll: Boolean): List<String> {
        val q = query.trim()
        val newest = names.asReversed()
        if (q.isNotEmpty()) return newest.filter { it.contains(q, ignoreCase = true) }
        return if (showAll) newest else newest.take(PREVIEW)
    }

    /** Whether the "Show all" / "Show fewer" button applies. */
    fun canExpand(names: List<String>, query: String): Boolean = query.isBlank() && names.size > PREVIEW

    /** The first character, uppercased, for the avatar; null for numbers, which get a phone icon. */
    fun initial(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.startsWith('+')) return null
        return String(Character.toChars(trimmed.codePointAt(0))).uppercase()
    }
}
