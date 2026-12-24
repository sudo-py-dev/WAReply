// Builds the texts to send, with their placeholders filled, and the waits between them.
package com.wareply.app.rules

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.random.Random

internal object ReplyBuilder {
    /** Placeholders the reply text may use, in the order the editor offers them. */
    val PLACEHOLDERS = listOf(
        "{name}", "{first_name}", "{last_name}", "{group}", "{message}",
        "{greeting}", "{time}", "{hour}", "{minute}", "{date}", "{day}", "{day_of_month}", "{month}", "{year}",
    )

    /** Placeholders for the text caught by a pattern rule's parentheses. */
    val CAPTURE_PLACEHOLDERS = (1..Rule.MAX_CAPTURES).map { "{capture_$it}" }

    fun plan(rule: Rule, chat: Conversation, body: String, now: LocalDateTime, locale: Locale, random: Random): PlannedReply {
        val usable = rule.replies.filter { it.isNotBlank() }
        val chosen = if (rule.replyMode == ReplyMode.RANDOM && usable.isNotEmpty()) listOf(usable.random(random)) else usable
        val low = rule.delayMin.coerceIn(0, Rule.MAX_DELAY)
        val high = rule.delayMax.coerceIn(low, Rule.MAX_DELAY)
        val caught = TextMatcher.captures(rule, body)
        return PlannedReply(rule, chosen.map { fill(it, chat, body, now, locale, caught) }, random.nextInt(low, high + 1))
    }

    /**
     * The wait before each reply after the first, in milliseconds. A rule with a delay waits its own
     * random time before every reply, not just the first; one without a delay sends them [BETWEEN_REPLIES_MS] apart.
     */
    fun gaps(rule: Rule, count: Int, random: Random): List<Long> {
        val low = rule.delayMin.coerceIn(0, Rule.MAX_DELAY)
        val high = rule.delayMax.coerceIn(low, Rule.MAX_DELAY)
        return List(count.coerceIn(0, Rule.MAX_REPLIES)) {
            if (high == 0) BETWEEN_REPLIES_MS else maxOf(BETWEEN_REPLIES_MS, random.nextInt(low, high + 1) * 1000L)
        }
    }

    const val BETWEEN_REPLIES_MS = 1_500L

    /** What is left of a [delayMillis] wait after [spentMillis] already went by, for example on a server's answer. */
    fun remainingDelay(delayMillis: Long, spentMillis: Long): Long =
        (delayMillis - spentMillis.coerceAtLeast(0L)).coerceAtLeast(0L)

    fun fill(
        template: String,
        chat: Conversation,
        message: String,
        now: LocalDateTime,
        locale: Locale,
        captures: List<String> = emptyList(),
    ): String {
        val name = chat.sender?.trim().orEmpty()
        val values = mapOf(
            "{name}" to name,
            "{first_name}" to name.substringBefore(' '),
            "{last_name}" to name.substringAfter(' ', "").trim().substringAfterLast(' '),
            "{group}" to chat.title?.trim().orEmpty(),
            "{message}" to message.trim(),
            "{greeting}" to Greeting.forHour(now.hour, locale),
            "{time}" to now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)),
            "{hour}" to now.format(DateTimeFormatter.ofPattern("HH", locale)),
            "{minute}" to now.format(DateTimeFormatter.ofPattern("mm", locale)),
            "{date}" to now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
            "{day}" to now.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
            "{day_of_month}" to now.format(DateTimeFormatter.ofPattern("d", locale)),
            "{month}" to now.month.getDisplayName(TextStyle.FULL_STANDALONE, locale),
            "{year}" to now.format(DateTimeFormatter.ofPattern("yyyy", locale)),
        ) + CAPTURE_PLACEHOLDERS.mapIndexed { index, token -> token to captures.getOrElse(index) { "" } }
        // One pass, so text inserted by a placeholder is never expanded again.
        val out = StringBuilder()
        var index = 0
        while (index < template.length && out.length < MAX_FILLED) {
            val key = values.keys.firstOrNull { template.startsWith(it, index) }
            if (key != null) {
                val value = values.getValue(key)
                out.append(value, 0, minOf(value.length, MAX_FILLED - out.length))
                index += key.length
            } else {
                out.append(template[index])
                index++
            }
        }
        // Avoid cutting an emoji in the middle of its surrogate pair.
        if (out.lastOrNull()?.isHighSurrogate() == true) out.setLength(out.length - 1)
        return out.toString()
    }

    private const val MAX_FILLED = Rule.MAX_REPLY + Rule.MAX_MESSAGE
}
