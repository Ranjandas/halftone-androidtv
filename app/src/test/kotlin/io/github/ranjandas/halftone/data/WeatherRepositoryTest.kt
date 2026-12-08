package io.github.ranjandas.halftone.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.ranjandas.halftone.core.Place
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class WeatherRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val openMeteoJson = """
        {
          "current": {
            "temperature_2m": 21.6,
            "relative_humidity_2m": 57.4,
            "weather_code": 61,
            "wind_speed_10m": 13.5,
            "is_day": 1
          },
          "daily": {
            "time": ["2026-12-07", "2026-12-08", "2026-12-09"],
            "weather_code": [61, 0, 2],
            "temperature_2m_max": [24.6, 27, 24],
            "temperature_2m_min": [13.5, 15, 14],
            "sunrise": ["2026-12-07T05:55"],
            "sunset": ["2026-12-07T20:41"]
          }
        }
    """.trimIndent()

    private val metNorwayJson = """
        {
          "properties": {
            "timeseries": [
              {
                "time": "2026-12-07T02:00:00Z",
                "data": {
                  "instant": {"details": {"air_temperature": 19.0, "relative_humidity": 65.0, "wind_speed": 4.0}},
                  "next_1_hours": {"summary": {"symbol_code": "fair_day"}}
                }
              }
            ]
          }
        }
    """.trimIndent()

    @Test
    fun `uses Open-Meteo primary, persists cache, and falls back to MET Norway on error`() = runTest {
        val ds = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("weather_cache.preferences_pb") },
        )
        var failPrimary = false
        val fakeClient = object : WeatherHttpClient {
            override suspend fun getText(url: String, headers: Map<String, String>): String {
                return when {
                    "open-meteo.com/v1/forecast" in url -> {
                        if (failPrimary) throw IOException("Open-Meteo down")
                        openMeteoJson
                    }
                    "api.met.no/weatherapi/locationforecast" in url -> metNorwayJson
                    "api.met.no/weatherapi/sunrise" in url -> "{}"
                    "geocoding-api.open-meteo.com" in url -> """{"results":[{"name":"Sydney","latitude":-33.87,"longitude":151.21,"admin1":"NSW","country":"Australia"}]}"""
                    "ipapi.co" in url -> """{"city":"Melbourne","region":"Victoria","country_name":"Australia","latitude":-37.81,"longitude":144.96}"""
                    else -> throw IOException("Unexpected $url")
                }
            }
        }

        var nowMs = 1_796_644_800_000L
        val repo = WeatherRepository(
            dataStore = ds,
            httpClient = fakeClient,
            nowMsProvider = { nowMs },
        )
        val place = Place("Melbourne", -37.81, 144.96)

        repo.refreshIfNeeded(place, force = true)
        assertNotNull(repo.state.value.cache)
        assertEquals("Open-Meteo", repo.state.value.cache!!.data.provider)
        assertFalse(repo.state.value.failed)

        // Reloading from DataStore preserves cached forecast
        val repoReloaded = WeatherRepository(dataStore = ds, httpClient = fakeClient, nowMsProvider = { nowMs })
        repoReloaded.loadCached(place)
        assertEquals(22, repoReloaded.state.value.cache?.data?.t)

        // When Open-Meteo fails, MET Norway fallback takes over cleanly
        failPrimary = true
        nowMs += 40 * 60_000L
        repo.refreshIfNeeded(place, force = false)
        assertEquals("MET Norway", repo.state.value.cache?.data?.provider)
        assertFalse(repo.state.value.failed)

        // Geocoding & IP detection
        val places = repo.searchPlaces("Sydney")
        assertEquals("Sydney", places.first().name)
        val detected = repo.detectPlace()
        assertEquals("Melbourne", detected.name)
        assertTrue(detected.detail.contains("Australia"))
    }
}
