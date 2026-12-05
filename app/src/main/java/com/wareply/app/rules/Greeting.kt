// The {greeting} placeholder: a hello that fits the hour, in the reply language.
package com.wareply.app.rules

import java.util.Locale

object Greeting {
    private enum class Part { MORNING, AFTERNOON, EVENING }

    private fun part(hour: Int): Part = when (hour) {
        in 5..11 -> Part.MORNING
        in 12..17 -> Part.AFTERNOON
        else -> Part.EVENING
    }

    /** "Good morning" and its Hebrew or Arabic equivalent. Other languages get English. */
    fun forHour(hour: Int, locale: Locale): String = when (locale.language) {
        "he", "iw" -> when (part(hour)) {
            Part.MORNING -> "בוקר טוב"
            Part.AFTERNOON -> "צהריים טובים"
            Part.EVENING -> "ערב טוב"
        }

        "ar" -> when (part(hour)) {
            Part.MORNING -> "صباح الخير"
            Part.AFTERNOON, Part.EVENING -> "مساء الخير"
        }

        else -> when (part(hour)) {
            Part.MORNING -> "Good morning"
            Part.AFTERNOON -> "Good afternoon"
            Part.EVENING -> "Good evening"
        }
    }
}
