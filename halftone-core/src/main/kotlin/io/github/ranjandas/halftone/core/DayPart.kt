package io.github.ranjandas.halftone.core

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Parts of the day for the "Follows the day" theme.
 * With sunrise and sunset known, the parts follow the sun instead (see [dayPartBounds]).
 */
enum class DayPart(
    val key: String,
    val label: String,
    val fallbackHour: Int,
    val defaultThemeId: String,
) {
    DAWN("dawn", "Dawn", 5, "riso"),
    DAY("day", "Day", 9, "seaglass"),
    GOLDEN("golden", "Golden hour", 16, "kraft"),
    NIGHT("night", "Night", 19, "nightpaper");

    companion object {
        val DEFAULT_THEMES: Map<String, String> = entries.associate { it.key to it.defaultThemeId }
        fun byKey(key: String): DayPart? = entries.firstOrNull { it.key == key }
    }
}

data class SunTimes(
    val riseMinutes: Int,
    val setMinutes: Int,
)

data class DayPartBounds(
    val dawn: Int,
    val day: Int,
    val golden: Int,
    val night: Int,
) {
    operator fun get(part: DayPart): Int = when (part) {
        DayPart.DAWN -> dawn
        DayPart.DAY -> day
        DayPart.GOLDEN -> golden
        DayPart.NIGHT -> night
    }
}

object DayPartCalculator {
    private val ISO_TIME_REGEX = Regex("""T(\d{2}):(\d{2})""")

    fun timeOf(iso: String?): Pair<Int, Int>? {
        if (iso.isNullOrEmpty()) return null
        val match = ISO_TIME_REGEX.find(iso) ?: return null
        val h = match.groupValues[1].toInt()
        val m = match.groupValues[2].toInt()
        return h to m
    }

    /** Which part of the day an hour (0-23) falls in. Hours before 5 am count as night. */
    fun dayPart(hour: Int): DayPart {
        if (hour < DayPart.DAWN.fallbackHour) return DayPart.NIGHT
        var part = DayPart.DAWN
        for (p in DayPart.entries) {
            if (hour >= p.fallbackHour) part = p
        }
        return part
    }

    /**
     * Sunrise and sunset for a date (YYYY-MM-DD) from forecast arrays, as minutes after midnight
     * in the place's own time, or null when the forecast doesn't cover that day.
     */
    fun sunTimes(
        days: List<String>?,
        sunrise: List<String>?,
        sunset: List<String>?,
        date: String,
    ): SunTimes? {
        if (days == null) return null
        val i = days.indexOf(date)
        if (i < 0) return null
        val rise = timeOf(sunrise?.getOrNull(i)) ?: return null
        val set = timeOf(sunset?.getOrNull(i)) ?: return null
        return SunTimes(
            riseMinutes = rise.first * 60 + rise.second,
            setMinutes = set.first * 60 + set.second,
        )
    }

    /**
     * When each part of the day starts, in minutes after midnight. Dawn starts 45 minutes before sunrise,
     * day 2 hours after it, golden hour 90 minutes before sunset and night 30 minutes after it.
     * Without sun times, uses the fixed fallback hours in [DayPart].
     */
    fun dayPartBounds(sun: SunTimes?): DayPartBounds {
        if (sun == null) {
            return DayPartBounds(
                dawn = DayPart.DAWN.fallbackHour * 60,
                day = DayPart.DAY.fallbackHour * 60,
                golden = DayPart.GOLDEN.fallbackHour * 60,
                night = DayPart.NIGHT.fallbackHour * 60,
            )
        }
        val golden = sun.setMinutes - 90
        return DayPartBounds(
            dawn = sun.riseMinutes - 45,
            day = min(sun.riseMinutes + 120, golden),
            golden = golden,
            night = sun.setMinutes + 30,
        )
    }

    /** The [DayPart] at a time in minutes after midnight. */
    fun dayPartAt(minutes: Int, sun: SunTimes? = null): DayPart {
        val b = dayPartBounds(sun)
        return when {
            minutes >= b.night || minutes < b.dawn -> DayPart.NIGHT
            minutes >= b.golden -> DayPart.GOLDEN
            minutes >= b.day -> DayPart.DAY
            else -> DayPart.DAWN
        }
    }

    /** A time in the middle of a part of the day, in minutes after midnight (for previewing it). */
    fun dayPartMiddle(part: DayPart, sun: SunTimes? = null): Int {
        val b = dayPartBounds(sun)
        val next = when (part) {
            DayPart.DAWN -> b.day
            DayPart.DAY -> b.golden
            DayPart.GOLDEN -> b.night
            DayPart.NIGHT -> b.dawn + 1440
        }
        return ((b[part] + next) / 2.0).roundToInt() % 1440
    }

    /**
     * The theme id actually shown: the chosen one, or for "auto" the theme picked for the part of the day.
     */
    fun resolveThemeId(
        choice: String,
        hour: Int,
        minute: Int = 0,
        sun: SunTimes? = null,
        themes: Map<String, String>? = null,
    ): String {
        if (choice != "auto") return choice
        val part = dayPartAt(hour * 60 + minute, sun)
        val candidate = themes?.get(part.key)
        return if (candidate != null && HalftoneThemes.BY_ID.containsKey(candidate)) {
            candidate
        } else {
            part.defaultThemeId
        }
    }
}
