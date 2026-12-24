// Home search: it only appears once the list is long enough to need it.
package com.wareply.app.ui.home

/** Search and filter show from this many rules on. */
internal const val SEARCH_MIN_RULES = 6

internal fun showSearch(ruleCount: Int): Boolean = ruleCount >= SEARCH_MIN_RULES
