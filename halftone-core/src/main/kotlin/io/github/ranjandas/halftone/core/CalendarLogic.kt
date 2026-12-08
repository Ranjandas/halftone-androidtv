package io.github.ranjandas.halftone.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale

@Serializable
data class CalendarEvent(
    val title: String,
    val allDay: Boolean,
    val utc: Boolean,
    val y: Int,
    val mo: Int,
    val d: Int,
    val h: Int,
    val mi: Int,
    val repeats: Boolean = false,
)

@Serializable
data class CalendarCache(
    val url: String,
    val atMs: Long,
    val events: List<CalendarEvent>,
)

/**
 * Private iCal (.ics) parsing, URL normalization, and today's calendar line selection
 * for the Morning edition header. Matches Halftone core.js semantics.
 */
object CalendarLogic {
    const val CAL_REFRESH_MS: Long = 30L * 60 * 1000

    private val json = Json { ignoreUnknownKeys = true }
    private val UNESCAPE_NEWLINE = Regex("""\\n""", RegexOption.IGNORE_CASE)
    private val UNESCAPE_CHAR = Regex("""\\([,;\\])""")
    private val UNFOLD_REGEX = Regex("""\r?\n[ \t]""")
    private val LINE_SPLIT_REGEX = Regex("""\r?\n""")
    private val DTSTART_REGEX = Regex("""^(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2})\d{0,2}(Z?))?$""")
    private val WEBCAL_PREFIX_REGEX = Regex("""^webcal://""", RegexOption.IGNORE_CASE)
    private val HTTP_URL_REGEX = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)

    /** Text of an iCal property value: unescape commas, semicolons, backslashes, and newlines. */
    fun icsText(v: String): String =
        v.replace(UNESCAPE_NEWLINE, " ")
            .replace(UNESCAPE_CHAR, "$1")
            .trim()

    /**
     * Events from an iCal (.ics) file.
     * Times without `Z` are taken as the TV's own time zone. Repeating events are marked, not expanded.
     */
    fun parseIcs(text: String?): List<CalendarEvent> {
        if (text.isNullOrEmpty()) return emptyList()
        val lines = text.replace(UNFOLD_REGEX, "").split(LINE_SPLIT_REGEX)
        val out = mutableListOf<CalendarEvent>()
        var inEvent = false
        var title: String? = null
        var repeats = false
        var startParsed: StartParts? = null

        for (line in lines) {
            if (line == "BEGIN:VEVENT") {
                inEvent = true
                title = null
                repeats = false
                startParsed = null
                continue
            }
            if (line == "END:VEVENT") {
                if (inEvent && startParsed != null) {
                    out += CalendarEvent(
                        title = title?.takeIf { it.isNotEmpty() } ?: "Event",
                        allDay = startParsed.allDay,
                        utc = startParsed.utc,
                        y = startParsed.y,
                        mo = startParsed.mo,
                        d = startParsed.d,
                        h = startParsed.h,
                        mi = startParsed.mi,
                        repeats = repeats,
                    )
                }
                inEvent = false
                continue
            }
            if (!inEvent) continue
            val colonIdx = line.indexOf(':')
            if (colonIdx < 0) continue
            val name = line.substring(0, colonIdx).substringBefore(';').uppercase(Locale.US)
            val value = line.substring(colonIdx + 1)
            when (name) {
                "SUMMARY" -> title = icsText(value)
                "RRULE" -> repeats = true
                "DTSTART" -> {
                    val m = DTSTART_REGEX.matchEntire(value.trim())
                    if (m != null) {
                        val hourGroup = m.groupValues[4]
                        val minGroup = m.groupValues[5]
                        startParsed = StartParts(
                            y = m.groupValues[1].toInt(),
                            mo = m.groupValues[2].toInt(),
                            d = m.groupValues[3].toInt(),
                            allDay = hourGroup.isEmpty(),
                            h = hourGroup.toIntOrNull() ?: 0,
                            mi = minGroup.toIntOrNull() ?: 0,
                            utc = m.groupValues[6] == "Z",
                        )
                    }
                }
            }
        }
        return out
    }

    /** When an event starts in the supplied [zone]. */
    fun eventStart(event: CalendarEvent, zone: ZoneId): ZonedDateTime? = runCatching {
        if (event.utc) {
            ZonedDateTime.of(event.y, event.mo, event.d, event.h, event.mi, 0, 0, ZoneOffset.UTC)
                .withZoneSameInstant(zone)
        } else {
            ZonedDateTime.of(event.y, event.mo, event.d, event.h, event.mi, 0, 0, zone)
        }
    }.getOrNull()

    /**
     * The morning edition's calendar line for today: the next timed event that hasn't started
     * more than 15 minutes ago (`6:30 pm · Dinner`), else an all-day event (`Today · Bin night`), else `""`.
     */
    fun calendarLine(events: List<CalendarEvent>?, now: ZonedDateTime, h24: Boolean): String {
        if (events.isNullOrEmpty()) return ""
        val targetDate = now.toLocalDate()
        val today = events
            .asSequence()
            .filter { !it.repeats }
            .mapNotNull { ev -> eventStart(ev, now.zone)?.let { ev to it } }
            .filter { (_, at) -> at.toLocalDate() == targetDate }
            .toList()

        fun cut(t: String): String =
            if (t.length > 28) t.substring(0, 27).trimEnd() + "…" else t

        val cutoffMs = now.toInstant().toEpochMilli() - 15L * 60_000L
        val next = today
            .filter { (ev, at) -> !ev.allDay && at.toInstant().toEpochMilli() >= cutoffMs }
            .minByOrNull { (_, at) -> at.toInstant().toEpochMilli() }

        if (next != null) {
            val (ev, at) = next
            val c = ClockAndEdition.clockParts(at.hour, at.minute, h24)
            val suffixPart = if (c.suffix.isNotEmpty()) " ${c.suffix.lowercase(Locale.US)}" else ""
            return "${c.hours}:${c.minutes}$suffixPart · ${cut(ev.title)}"
        }

        val allDay = today.firstOrNull { (ev, _) -> ev.allDay }
        return if (allDay != null) "Today · ${cut(allDay.first.title)}" else ""
    }

    /** `webcal://` links are rewritten to `https://`. Anything else that isn't `http(s)` is refused (`""`). */
    fun calendarUrl(link: String?): String {
        val normalized = (link ?: "").trim().replace(WEBCAL_PREFIX_REGEX, "https://")
        return if (HTTP_URL_REGEX.matches(normalized)) normalized else ""
    }

    fun needsRefresh(cache: CalendarCache?, url: String?, nowMs: Long): Boolean {
        if (url.isNullOrBlank()) return false
        if (cache == null || cache.url != url) return true
        return (nowMs - cache.atMs) >= CAL_REFRESH_MS
    }

    fun encodeCache(cache: CalendarCache): String = json.encodeToString(cache)

    fun decodeCache(raw: String?): CalendarCache? =
        if (raw.isNullOrBlank()) null else runCatching { json.decodeFromString<CalendarCache>(raw) }.getOrNull()

    private data class StartParts(
        val y: Int,
        val mo: Int,
        val d: Int,
        val allDay: Boolean,
        val h: Int,
        val mi: Int,
        val utc: Boolean,
    )
}
