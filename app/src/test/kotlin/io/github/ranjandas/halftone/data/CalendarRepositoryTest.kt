package io.github.ranjandas.halftone.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class CalendarRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val sampleIcs = """
        BEGIN:VCALENDAR
        BEGIN:VEVENT
        SUMMARY:Movie night
        DTSTART:20261208T200000
        END:VEVENT
        END:VCALENDAR
    """.trimIndent()

    @Test
    fun `fetches, caches, throttles 30-minute refreshes, and retains cache on error`() = runTest {
        val ds = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("calendar_cache.preferences_pb") },
        )
        var calls = 0
        var shouldFail = false
        val client = object : WeatherHttpClient {
            override suspend fun getText(url: String, headers: Map<String, String>): String {
                calls++
                if (shouldFail) throw IOException("Network offline")
                return sampleIcs
            }
        }

        var nowMs = 1_796_644_800_000L
        val url = "https://example.com/private.ics"
        val repo = CalendarRepository(dataStore = ds, httpClient = client, nowMsProvider = { nowMs })

        repo.refreshIfNeeded(url, force = false)
        assertEquals(1, calls)
        assertNotNull(repo.state.value.cache)
        assertEquals("Movie night", repo.state.value.cache!!.events.single().title)

        // Throttled within 30 minutes
        nowMs += 10 * 60_000L
        repo.refreshIfNeeded(url, force = false)
        assertEquals(1, calls)

        // After 30 minutes, fetch errors retain last cached events silently
        shouldFail = true
        nowMs += 25 * 60_000L
        repo.refreshIfNeeded(url, force = false)
        assertEquals(2, calls)
        assertEquals("Movie night", repo.state.value.cache!!.events.single().title)

        // Fresh repository instance reloads persisted cache
        val reloaded = CalendarRepository(dataStore = ds, httpClient = client, nowMsProvider = { nowMs })
        reloaded.loadCached(url)
        assertEquals("Movie night", reloaded.state.value.cache?.events?.single()?.title)

        // Changing URL or clearing drops old cached line
        reloaded.loadCached("https://example.com/other.ics")
        assertNull(reloaded.state.value.cache)

        repo.clearCache()
        assertNull(repo.state.value.cache)
    }
}
