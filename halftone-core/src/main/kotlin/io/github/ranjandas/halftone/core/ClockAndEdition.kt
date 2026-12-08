package io.github.ranjandas.halftone.core

import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

data class ClockParts(
    val hours: String,
    val minutes: String,
    val suffix: String,
)

object ClockAndEdition {
    private fun pad2(n: Int): String = n.toString().padStart(2, '0')

    fun greeting(hour: Int): String = when {
        hour < 5 -> "Good night"
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        hour < 21 -> "Good evening"
        else -> "Good night"
    }

    /** Seconds -> "h:mm:ss". */
    fun formatDuration(totalSeconds: Double): String {
        val s = max(0, floor(totalSeconds).toLong())
        return "${s / 3600}:${pad2(((s / 60) % 60).toInt())}:${pad2((s % 60).toInt())}"
    }

    fun formatDuration(totalSeconds: Long): String {
        val s = max(0L, totalSeconds)
        return "${s / 3600}:${pad2(((s / 60) % 60).toInt())}:${pad2((s % 60).toInt())}"
    }

    /** Clock text parts for hour (0-23) and minute (0-59). */
    fun clockParts(hour: Int, minute: Int, h24: Boolean): ClockParts {
        val h = ((hour % 24) + 24) % 24
        val m = ((minute % 60) + 60) % 60
        return ClockParts(
            hours = if (h24) pad2(h) else ((h % 12).let { if (it == 0) 12 else it }).toString(),
            minutes = pad2(m),
            suffix = if (h24) "" else if (h < 12) "AM" else "PM",
        )
    }

    fun formatClockMinutes(minutesAfterMidnight: Int, h24: Boolean): String {
        val norm = ((minutesAfterMidnight % 1440) + 1440) % 1440
        val parts = clockParts(norm / 60, norm % 60, h24)
        return "${parts.hours}:${parts.minutes}" +
            if (parts.suffix.isNotEmpty()) " ${parts.suffix.lowercase()}" else ""
    }

    /** Clock text for an Open-Meteo local ISO time, in the 12- or 24-hour style. */
    fun formatLocalTime(iso: String?, h24: Boolean): String {
        val t = DayPartCalculator.timeOf(iso) ?: return ""
        val (h, m) = t
        if (h24) return "${pad2(h)}:${pad2(m)}"
        val h12 = (h % 12).let { if (it == 0) 12 else it }
        return "$h12:${pad2(m)} ${if (h < 12) "am" else "pm"}"
    }

    /** Celsius -> display degrees in the chosen unit ("C" or "F"). */
    fun temperature(celsius: Double, unit: String): String {
        val value = if (unit == "F") celsius * 9.0 / 5.0 + 32.0 else celsius
        return "${value.roundToInt()}°"
    }

    fun windSpeed(kmh: Double, unit: String): String =
        if (unit == "F") "${(kmh * 0.621).roundToInt()} mph" else "${kmh.roundToInt()} km/h"

    /** Day of the year, 1-366: used as the morning edition number. */
    fun dayOfYear(date: LocalDate): Int = date.dayOfYear

    fun wordOfTheDay(dayOfYear: Int, words: List<WordEntry> = Words.ALL): WordEntry =
        words[dayOfYear % words.size]

    fun wordOfTheDay(date: LocalDate, words: List<WordEntry> = Words.ALL): WordEntry =
        wordOfTheDay(dayOfYear(date), words)
}
