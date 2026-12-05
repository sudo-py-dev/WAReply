// The step-by-step rule setup: which questions a goal needs, when a step may continue, and the
// rule the answers make. It holds no screen code, so every path can be tested without a device.
package com.wareply.app.rules

/** What the user wants the new rule to do. */
enum class WizardGoal { AWAY, CLOSED, WELCOME, QUESTION, CUSTOM }

/** One screen of the wizard, in the order they appear. */
enum class WizardStep { GOAL, KEYWORDS, REPLY, WHO, WHEN, REVIEW }

/** Everything the user has chosen so far. [goal] is null until the first step is answered. */
data class WizardAnswers(
    val goal: WizardGoal? = null,
    /** Comma-separated words that start the reply, for [WizardGoal.QUESTION]. */
    val keywords: String = "",
    val reply: String = "",
    val contacts: ContactFilter = ContactFilter.EVERYONE,
    /** Also answer group chats. Off by default so a busy group is never flooded. */
    val groups: Boolean = false,
    /** For [WizardGoal.CUSTOM]: answer at any time. Otherwise [hours] decide. */
    val anyTime: Boolean = true,
    /** The days and hours the rule answers in, for [WizardGoal.CLOSED] and a custom rule with set hours. */
    val hours: Schedule = CLOSED_HOURS,
)

/** Nights, 18:00 to 9:00, every day. The same hours the closed template starts from. */
val CLOSED_HOURS = Schedule(days = (1..7).toSet(), start = 18 * 60, end = 9 * 60)

object RuleWizard {
    /** The steps this goal needs, in order. Without a goal only the first step is known. */
    fun steps(goal: WizardGoal?): List<WizardStep> = buildList {
        add(WizardStep.GOAL)
        if (goal == null) return@buildList
        if (goal == WizardGoal.QUESTION) add(WizardStep.KEYWORDS)
        add(WizardStep.REPLY)
        add(WizardStep.WHO)
        if (goal == WizardGoal.CLOSED || goal == WizardGoal.CUSTOM) add(WizardStep.WHEN)
        add(WizardStep.REVIEW)
    }

    /** The step after [step], or null on the last one. */
    fun next(goal: WizardGoal?, step: WizardStep): WizardStep? =
        steps(goal).let { list -> list.getOrNull(list.indexOf(step) + 1) }

    /** The step before [step], or null on the first one. */
    fun previous(goal: WizardGoal?, step: WizardStep): WizardStep? =
        steps(goal).let { list -> list.getOrNull(list.indexOf(step) - 1) }

    /** Whether the answers for [step] are complete enough to move on. */
    fun canContinue(step: WizardStep, answers: WizardAnswers): Boolean = when (step) {
        WizardStep.GOAL -> answers.goal != null
        WizardStep.KEYWORDS -> keywordList(answers.keywords).isNotEmpty() && answers.keywords.trim().length <= Rule.MAX_TRIGGER
        WizardStep.REPLY -> answers.reply.isNotBlank() && answers.reply.length <= Rule.MAX_REPLY
        WizardStep.WHO -> true
        WizardStep.WHEN -> (answers.anyTime && answers.goal == WizardGoal.CUSTOM) || answers.hours.days.isNotEmpty()
        WizardStep.REVIEW -> answers.goal != null && steps(answers.goal).dropLast(1).all { canContinue(it, answers) }
    }

    /** The non-empty keywords in [text], trimmed. */
    fun keywordList(text: String): List<String> = text.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * The rule the answers describe, or null while a required answer is missing. [name] is already
     * in the user's language. Delays and pauses are the same safe values the templates use.
     */
    fun build(answers: WizardAnswers, id: String, name: String): Rule? {
        val goal = answers.goal ?: return null
        if (!steps(goal).dropLast(1).all { canContinue(it, answers) }) return null
        val keywords = keywordList(answers.keywords).joinToString(", ")
        val template = when (goal) {
            WizardGoal.AWAY, WizardGoal.CUSTOM -> RuleTemplate.AWAY
            WizardGoal.CLOSED -> RuleTemplate.CLOSED
            WizardGoal.WELCOME -> RuleTemplate.WELCOME
            WizardGoal.QUESTION -> RuleTemplate.QUESTION
        }
        val base = RuleTemplates.build(template, id, name, answers.reply.trim(), keywords)
        val schedule = when (goal) {
            WizardGoal.CLOSED -> answers.hours
            WizardGoal.CUSTOM -> if (answers.anyTime) null else answers.hours
            else -> base.schedule
        }
        return RuleStore.sanitize(
            base.copy(
                schedule = schedule,
                contacts = answers.contacts,
                chats = if (answers.groups) ChatScope.ALL else ChatScope.DIRECT,
            ),
        )
    }
}
