// Time limits of a rule: its schedule, its pause for each chat, and a snooze.
package com.wareply.app.rules

import java.time.LocalDateTime

internal object RuleTimes {
    /** Every time window of a rule that has set times: the first one and the extra ones. */
    fun times(rule: Rule): List<Schedule> = listOfNotNull(rule.schedule) + if (rule.schedule == null) emptyList() else rule.moreTimes

    /** Whether [now] falls in any of the rule's time windows, or the rule has none. */
    fun inSchedule(rule: Rule, now: LocalDateTime): Boolean =
        rule.schedule == null || times(rule).any { inSchedule(it, now) }

    fun inSchedule(schedule: Schedule?, now: LocalDateTime): Boolean {
        if (schedule == null) return true
        val day = now.dayOfWeek.value
        val minute = now.hour * 60 + now.minute
        val previous = if (day == 1) 7 else day - 1
        return when {
            schedule.start == schedule.end -> day in schedule.days

            schedule.start < schedule.end -> day in schedule.days && minute in schedule.start until schedule.end

            // The window crosses midnight and belongs to the day it started on.
            else -> (day in schedule.days && minute >= schedule.start) ||
                (previous in schedule.days && minute < schedule.end)
        }
    }

    internal fun paused(rule: Rule, chat: Conversation, now: LocalDateTime, nowMillis: Long, history: ReplyHistory): Boolean {
        if (rule.once) return history.answeredOnce(rule.id, chat.key)
        if (rule.pauseUntil in 0 until MINUTES_PER_DAY) {
            val last = history.lastReply(rule.id, chat.key) ?: return false
            return pausedUntilTime(rule.pauseUntil, nowMillis - last, now)
        }
        if (rule.pauseMinutes <= 0) return false
        val last = history.lastReply(rule.id, chat.key) ?: return false
        return nowMillis - last in 0 until rule.pauseMinutes * 60_000L
    }

    /**
     * Whether a pause that lasts until [untilMinute] o'clock still runs, [sinceMillis] after the
     * reply that started it. The pause ends at the first such time after the reply, so a reply at
     * 20:00 with "until 9:00" stays quiet until 9:00 the next morning.
     */
    internal fun pausedUntilTime(untilMinute: Int, sinceMillis: Long, now: LocalDateTime): Boolean {
        if (sinceMillis < 0) return false
        val replied = now.minusNanos(sinceMillis * 1_000_000L)
        var end = replied.toLocalDate().atTime(untilMinute / 60, untilMinute % 60)
        if (!end.isAfter(replied)) end = end.plusDays(1)
        return now.isBefore(end)
    }

    /** Whether the rule is paused until a set time. A time further away than the longest pause is ignored. */
    fun snoozed(rule: Rule, nowMillis: Long): Boolean =
        rule.snoozedUntil > nowMillis && rule.snoozedUntil - nowMillis <= Rule.MAX_SNOOZE_MS

    private const val MINUTES_PER_DAY = 24 * 60
}
