// The step-by-step rule setup: which questions a goal needs, when a step may continue, and the
// rule the answers make. It holds no screen code, so every path can be tested without a device.
package com.wareply.app.rules

/** What the user wants the new rule to do. */
enum class WizardGoal { AWAY, CLOSED, WELCOME, QUESTION, MENU, CUSTOM }

/** One screen of the wizard, in the order they appear. */
enum class WizardStep { GOAL, KEYWORDS, REPLY, OPTIONS, WHO, WHEN, REVIEW }

/** One choice of a menu: what the person sends, such as "1", and the reply to it. */
data class MenuOption(val answer: String, val reply: String)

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
    /** The choices of a [WizardGoal.MENU], each saved as a follow-up reply of the menu rule. */
    val options: List<MenuOption> = emptyList(),
)

/** Nights, 18:00 to 9:00, every day. The same hours the closed template starts from. */
val CLOSED_HOURS = Schedule(days = (1..7).toSet(), start = 18 * 60, end = 9 * 60)

object RuleWizard {
    /** The steps this goal needs, in order. Without a goal only the first step is known. */
    fun steps(goal: WizardGoal?): List<WizardStep> = buildList {
        add(WizardStep.GOAL)
        if (goal == null) return@buildList
        if (goal == WizardGoal.QUESTION || goal == WizardGoal.MENU) add(WizardStep.KEYWORDS)
        add(WizardStep.REPLY)
        if (goal == WizardGoal.MENU) add(WizardStep.OPTIONS)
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

        WizardStep.OPTIONS ->
            answers.options.size in 1..MAX_OPTIONS &&
                answers.options.all { it.answer.isNotBlank() && it.answer.trim().length <= Rule.MAX_TRIGGER } &&
                answers.options.all { it.reply.isNotBlank() && it.reply.length <= Rule.MAX_REPLY } &&
                duplicateAnswers(answers.options).isEmpty()

        WizardStep.WHO -> true

        WizardStep.WHEN -> (answers.anyTime && answers.goal == WizardGoal.CUSTOM) || answers.hours.days.isNotEmpty()

        WizardStep.REVIEW -> answers.goal != null && steps(answers.goal).dropLast(1).all { canContinue(it, answers) }
    }

    /** The most choices a menu built here may have, so a menu and its replies stay easy to read. */
    const val MAX_OPTIONS = 9

    /** The indexes of options whose answer repeats an earlier one, ignoring case and spaces: only the first would ever answer. */
    fun duplicateAnswers(options: List<MenuOption>): Set<Int> {
        val seen = mutableSetOf<String>()
        return options.indices.filterTo(mutableSetOf()) { index ->
            val key = options[index].answer.trim().lowercase()
            key.isNotEmpty() && !seen.add(key)
        }
    }

    /** A follow-up reply of [parentId]: it answers when the next message is exactly [answer]. */
    fun followUp(parentId: String, id: String, answer: String, reply: String): Rule = RuleCleaner.sanitize(
        Rule(
            id = id, parentId = parentId, kind = TriggerKind.TEXT, matchType = MatchType.EXACT,
            trigger = answer.trim(), replies = listOf(reply),
        ),
    )

    /** The follow-up replies a menu's options make, one per option, with ids from [newId]. Empty for other goals. */
    fun followUps(answers: WizardAnswers, parentId: String, newId: () -> String): List<Rule> =
        if (answers.goal != WizardGoal.MENU) emptyList() else answers.options.map { followUp(parentId, newId(), it.answer, it.reply) }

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
            WizardGoal.QUESTION, WizardGoal.MENU -> RuleTemplate.QUESTION
        }
        val base = RuleTemplates.build(template, id, name, answers.reply.trim(), keywords)
        val schedule = when (goal) {
            WizardGoal.CLOSED -> answers.hours
            WizardGoal.CUSTOM -> if (answers.anyTime) null else answers.hours
            else -> base.schedule
        }
        return RuleCleaner.sanitize(
            base.copy(
                schedule = schedule,
                contacts = answers.contacts,
                chats = if (answers.groups) ChatScope.ALL else ChatScope.DIRECT,
            ),
        )
    }
}
