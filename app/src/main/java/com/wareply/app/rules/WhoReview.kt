// Rules whose meaning changed when a chat list started to decide on its own who gets replies.
package com.wareply.app.rules

/**
 * Before, a rule with a list of chats AND a sender setting (saved contacts, or numbers not in contacts) answered only
 * chats that passed both. Now the list alone decides, so such a rule could start answering people its owner had left
 * out. It is turned off and marked instead, and the owner decides.
 */
object WhoReview {
    /** True when the rule's answer depended on both the list and the sender setting. The setting never applied to groups. */
    fun changed(rule: Rule): Boolean =
        rule.only.isNotEmpty() && rule.contacts != ContactFilter.EVERYONE && rule.chats != ChatScope.GROUPS

    /** [rules] with every changed rule turned off and marked for review; the others as they were. */
    fun mark(rules: List<Rule>): List<Rule> =
        rules.map { if (changed(it)) it.copy(enabled = false, reviewWho = true) else it }
}
