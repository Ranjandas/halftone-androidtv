package io.github.ranjandas.halftone.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WeatherModelTest {

    private val openMeteoSample = """
        {
          "current": {
            "temperature_2m": 21.6,
            "relative_humidity_2m": 57.4,
            "weather_code": 61,
            "wind_speed_10m": 13.5,
            "is_day": 0
          },
          "daily": {
            "time": ["2026-12-07", "2026-12-08", "2026-12-09", "2026-12-10", "2026-12-11", "2026-12-12"],
            "weather_code": [61, 0, 2, 45, 71, 95],
            "temperature_2m_max": [24.6, 27, 24, 18, 20, 26],
            "temperature_2m_min": [13.5, 15, 14, 12, 13, 16],
            "sunrise": ["2026-12-07T05:55"],
            "sunset": ["2026-12-07T20:41"]
          }
        }
    """.trimIndent()

    @Test
    fun `parseOpenMeteoForecast maps current, 5-day, and sun times`() {
        val w = WeatherModel.parseOpenMeteoForecast(openMeteoSample)
        assertNotNull(w)
        w!!
        assertEquals(22, w.t)
        assertEquals("Light rain", w.c)
        assertEquals("rain", w.i)
        assertFalse(w.isDay)
        assertEquals(25, w.hi)
        assertEquals(14, w.lo)
        assertEquals(57, w.h)
        assertEquals(14, w.w)
        assertEquals("Open-Meteo", w.provider)
        assertEquals(listOf("sun", "pc", "fog", "snow", "storm"), w.d.map { it.icon })
        assertEquals(DailyForecast("sun", 27, 15, "2026-12-08"), w.d[0])
        assertEquals("2026-12-07T20:41", w.sunset[0])
    }

    @Test
    fun `parseOpenMeteoForecast rejects malformed responses and unknown codes fall back`() {
        assertNull(WeatherModel.parseOpenMeteoForecast("{}"))
        assertNull(WeatherModel.parseOpenMeteoForecast("""{"current":{"temperature_2m":3}}"""))
        assertEquals("cloud" to "Cloudy", WeatherModel.describeWeather(42))
        for ((icon, _) in WeatherModel.WMO.values) {
            assertTrue("$icon has weather pattern", PatternResolver.WEATHER_PATTERN.containsKey(icon))
        }
    }

    @Test
    fun `forecast and geocoding URLs use dot decimals and encoded queries`() {
        val u = WeatherModel.forecastUrl(Place("Melbourne", -37.8136, 144.9631))
        assertTrue(u.startsWith("https://api.open-meteo.com/v1/forecast?latitude=-37.81&longitude=144.96&"))
        assertTrue("sunset" in u)
        assertTrue("timezone=auto" in u)
        assertEquals(
            "https://geocoding-api.open-meteo.com/v1/search?name=S%C3%A3o%20Paulo&count=5&language=en&format=json",
            WeatherModel.placeSearchUrl(" São Paulo "),
        )
    }

    @Test
    fun `parseOpenMeteoPlaces filters invalid rows and formats admin + country`() {
        val raw = """
            {
              "results": [
                {"name": "Hobart", "latitude": -42.88, "longitude": 147.33, "admin1": "Tasmania", "country": "Australia"},
                {"name": "Broken"}
              ]
            }
        """.trimIndent()
        assertEquals(
            listOf(PlaceResult("Hobart", "Tasmania, Australia", -42.88, 147.33)),
            WeatherModel.parseOpenMeteoPlaces(raw),
        )
        assertEquals(emptyList<PlaceResult>(), WeatherModel.parseOpenMeteoPlaces("{}"))
    }

    @Test
    fun `parseMetNorwayForecast aggregates current and daily highs lows with sunrise`() {
        val metJson = """
            {
              "properties": {
                "timeseries": [
                  {
                    "time": "2026-12-07T02:00:00Z",
                    "data": {
                      "instant": {"details": {"air_temperature": 18.4, "relative_humidity": 61.0, "wind_speed": 4.0}},
                      "next_1_hours": {"summary": {"symbol_code": "partlycloudy_day"}}
                    }
                  },
                  {
                    "time": "2026-12-07T06:00:00Z",
                    "data": {
                      "instant": {"details": {"air_temperature": 23.2, "relative_humidity": 50.0, "wind_speed": 5.0}},
                      "next_1_hours": {"summary": {"symbol_code": "clearsky_day"}}
                    }
                  },
                  {
                    "time": "2026-12-08T02:00:00Z",
                    "data": {
                      "instant": {"details": {"air_temperature": 14.0, "relative_humidity": 70.0, "wind_speed": 2.0}},
                      "next_6_hours": {"summary": {"symbol_code": "rainshowers_day"}}
                    }
                  },
                  {
                    "time": "2026-12-08T05:00:00Z",
                    "data": {
                      "instant": {"details": {"air_temperature": 21.0, "relative_humidity": 55.0, "wind_speed": 3.0}},
                      "next_6_hours": {"summary": {"symbol_code": "heavyrain"}}
                    }
                  }
                ]
              }
            }
        """.trimIndent()
        val sunJson = """
            {
              "properties": {
                "sunrise": {"time": "2026-12-07T05:50:00Z"},
                "sunset": {"time": "2026-12-07T20:40:00Z"}
              }
            }
        """.trimIndent()

        val w = WeatherModel.parseMetNorwayForecast(metJson, sunJson, ZoneId.of("UTC"))
        assertNotNull(w)
        w!!
        assertEquals("MET Norway", w.provider)
        assertEquals(18, w.t)
        assertEquals("pc", w.i)
        assertTrue(w.isDay)
        assertEquals(14, w.w) // 4.0 m/s * 3.6 = 14.4 -> 14 km/h
        assertEquals(23, w.hi)
        assertEquals(18, w.lo)
        assertEquals(1, w.d.size)
        assertEquals(DailyForecast("rain", 21, 14, "2026-12-08"), w.d[0])
        assertEquals("2026-12-07T05:50", w.sunrise[0])
        assertEquals("2026-12-07T20:40", w.sunset[0])
    }

    @Test
    fun `needsRefresh and weatherStatus handle loading, live, offline and old states`() {
        val place = Place("Melbourne", -37.81, 144.96)
        val atMs = ZonedDateTime.of(2026, 12, 7, 9, 41, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        val dummy = WeatherModel.parseOpenMeteoForecast(openMeteoSample)!!
        val cache = WeatherCache(WeatherModel.placeKey(place), atMs, dummy)

        assertTrue(WeatherModel.needsRefresh(null, place, atMs))
        assertFalse(WeatherModel.needsRefresh(cache, place, atMs + 10 * 60_000L))
        assertTrue(WeatherModel.needsRefresh(cache, place, atMs + 31 * 60_000L))
        assertTrue(WeatherModel.needsRefresh(cache, Place("Other", 1.0, 2.0), atMs))

        assertEquals(
            WeatherStatus(WeatherStatusState.LOADING, "Getting the weather…"),
            WeatherModel.weatherStatus(null, failed = false, nowMs = atMs, h24 = false, zoneId = ZoneId.of("UTC")),
        )
        assertEquals(
            WeatherStatus(WeatherStatusState.NONE, "Weather unavailable"),
            WeatherModel.weatherStatus(null, failed = true, nowMs = atMs, h24 = false, zoneId = ZoneId.of("UTC")),
        )
        assertEquals(
            WeatherStatus(WeatherStatusState.LIVE, "Updated 9:41 am"),
            WeatherModel.weatherStatus(cache, failed = false, nowMs = atMs + 60_000L, h24 = false, zoneId = ZoneId.of("UTC")),
        )
        assertEquals(
            WeatherStatus(WeatherStatusState.OFFLINE, "Offline · updated 09:41"),
            WeatherModel.weatherStatus(cache, failed = true, nowMs = atMs + 60_000L, h24 = true, zoneId = ZoneId.of("UTC")),
        )
        assertEquals(
            WeatherStatusState.OLD,
            WeatherModel.weatherStatus(cache, failed = true, nowMs = atMs + 4 * 3_600_000L, h24 = false, zoneId = ZoneId.of("UTC")).state,
        )
    }
}
