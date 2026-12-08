package io.github.ranjandas.halftone.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CalendarLogicTest {

    @Test
    fun `parses unfolded lines, escaped characters, UTC and floating dates, and RRULE flags`() {
        val ics = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "SUMMARY:Dinner\\, wine\\; & chat\\\\",
            " line two\\nwith friends",
            "DTSTART:20261208T183000",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "SUMMARY:UTC Sync",
            "DTSTART:20261208T073000Z",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "SUMMARY:Bin night",
            "DTSTART;VALUE=DATE:20261208",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "SUMMARY:Standup",
            "DTSTART:20261208T090000",
            "RRULE:FREQ=DAILY",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261208T100000",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")

        val events = CalendarLogic.parseIcs(ics)
        assertEquals(5, events.size)
        assertEquals("Dinner, wine; & chat\\line two with friends", events[0].title)
        assertFalse(events[0].utc)
        assertFalse(events[0].allDay)
        assertEquals(18, events[0].h)
        assertEquals(30, events[0].mi)

        assertTrue(events[1].utc)
        assertTrue(events[2].allDay)
        assertTrue(events[3].repeats)
        assertEquals("Event", events[4].title)
    }

    @Test
    fun `selects next timed event with 15 min grace window else all-day and skips repeating events`() {
        val zone = ZoneId.of("Australia/Melbourne")
        val events = listOf(
            CalendarEvent("Morning standup", allDay = false, utc = false, y = 2026, mo = 12, d = 8, h = 9, mi = 0, repeats = true),
            CalendarEvent("Dentist", allDay = false, utc = false, y = 2026, mo = 12, d = 8, h = 10, mi = 0, repeats = false),
            CalendarEvent("Very long dinner celebration with the neighbors", allDay = false, utc = false, y = 2026, mo = 12, d = 8, h = 18, mi = 30, repeats = false),
            CalendarEvent("Bin night", allDay = true, utc = false, y = 2026, mo = 12, d = 8, h = 0, mi = 0, repeats = false),
        )

        // At 10:10 am -> Dentist started 10 min ago (within 15 min grace window)
        val duringDentist = ZonedDateTime.of(2026, 12, 8, 10, 10, 0, 0, zone)
        assertEquals("10:00 am · Dentist", CalendarLogic.calendarLine(events, duringDentist, h24 = false))
        assertEquals("10:00 · Dentist", CalendarLogic.calendarLine(events, duringDentist, h24 = true))

        // At 10:16 am -> Dentist is >15 min past, next is truncated 6:30 pm dinner
        val afternoon = ZonedDateTime.of(2026, 12, 8, 10, 16, 0, 0, zone)
        assertEquals("6:30 pm · Very long dinner celebratio…", CalendarLogic.calendarLine(events, afternoon, h24 = false))

        // At 8:00 pm -> timed events done, falls back to all-day event
        val night = ZonedDateTime.of(2026, 12, 8, 20, 0, 0, 0, zone)
        assertEquals("Today · Bin night", CalendarLogic.calendarLine(events, night, h24 = false))

        // Next day -> empty
        val tomorrow = ZonedDateTime.of(2026, 12, 9, 9, 0, 0, 0, zone)
        assertEquals("", CalendarLogic.calendarLine(events, tomorrow, h24 = false))
    }

    @Test
    fun `converts UTC event into local timezone`() {
        val zone = ZoneId.of("UTC")
        val melbourne = ZoneId.of("Australia/Melbourne") // +11:00 in December (AEDT)
        val utcEvent = CalendarEvent("Rocket launch", allDay = false, utc = true, y = 2026, mo = 12, d = 8, h = 7, mi = 30)

        val melStart = CalendarLogic.eventStart(utcEvent, melbourne)!!
        assertEquals(18, melStart.hour)
        assertEquals(30, melStart.minute)

        val utcStart = CalendarLogic.eventStart(utcEvent, zone)!!
        assertEquals(7, utcStart.hour)
    }

    @Test
    fun `normalizes webcal links and rejects non-http links`() {
        assertEquals(
            "https://calendar.google.com/calendar/ical/secret/basic.ics",
            CalendarLogic.calendarUrl("  webcal://calendar.google.com/calendar/ical/secret/basic.ics  "),
        )
        assertEquals(
            "https://example.com/cal.ics",
            CalendarLogic.calendarUrl("WEBCAL://example.com/cal.ics"),
        )
        assertEquals("http://localhost:8080/cal.ics", CalendarLogic.calendarUrl("http://localhost:8080/cal.ics"))
        assertEquals("", CalendarLogic.calendarUrl("javascript:alert(1)"))
        assertEquals("", CalendarLogic.calendarUrl("ftp://example.com/cal.ics"))
        assertEquals("", CalendarLogic.calendarUrl("https://has space/cal.ics"))
        assertEquals("", CalendarLogic.calendarUrl("   "))
    }
}
