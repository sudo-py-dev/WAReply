// Ready-made starting points for a first rule. The texts come from the app's own language files;
// this file only decides how each template behaves.
package com.wareply.app.rules

enum class RuleTemplate { AWAY, CLOSED, WELCOME, QUESTION }

object RuleTemplates {
    /** The rule a template starts from. [name] and [reply] are already in the user's language. */
    fun build(template: RuleTemplate, id: String, name: String, reply: String, keywords: String = ""): Rule {
        val base = Rule(id = id, name = name, replies = listOf(reply))
        return when (template) {
            // Every direct message, but only once an hour per chat so a long chat is not flooded.
            RuleTemplate.AWAY -> base.copy(kind = TriggerKind.ANY, pauseMinutes = 60, delayMin = 2, delayMax = 5)

            // Every night from 18:00 to 9:00. A rule has one schedule, so weekends are left for the user to add.
            RuleTemplate.CLOSED -> base.copy(
                kind = TriggerKind.ANY,
                pauseMinutes = 120,
                delayMin = 2,
                delayMax = 5,
                schedule = Schedule(days = (1..7).toSet(), start = 18 * 60, end = 9 * 60),
            )

            RuleTemplate.WELCOME -> base.copy(kind = TriggerKind.FIRST_MESSAGE, once = true, delayMin = 2, delayMax = 5)

            RuleTemplate.QUESTION -> base.copy(
                kind = TriggerKind.TEXT,
                matchType = MatchType.CONTAINS,
                trigger = keywords,
                pauseMinutes = 5,
            )
        }
    }
}
