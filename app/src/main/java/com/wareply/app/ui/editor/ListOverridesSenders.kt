// Whether a rule has a sender setting that its list of chats makes useless. Pure logic, so it can be tested.
package com.wareply.app.ui.editor

import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.Rule

internal object ListOverridesSenders {
    /** True when "only these chats" has names while the sender setting is not "everyone": the list decides and the setting is not used. */
    fun applies(rule: Rule): Boolean = rule.only.isNotEmpty() && rule.contacts != ContactFilter.EVERYONE
}
