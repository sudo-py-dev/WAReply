
package com.wareply.app.ui.home

import com.wareply.app.rules.RuleSettings

/** Changes only the chosen rule. Enabling a menu must not silently enable other replies. */
internal fun withRuleEnabled(settings: RuleSettings, id: String, enabled: Boolean): RuleSettings =
    settings.copy(rules = settings.rules.map { if (it.id == id) it.copy(enabled = enabled) else it })
