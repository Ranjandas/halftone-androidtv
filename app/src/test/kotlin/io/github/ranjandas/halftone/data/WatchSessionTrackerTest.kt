package io.github.ranjandas.halftone.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WatchSessionTrackerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(WatchSessionTracker.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `persists watching session across hours in another app and Activity recreation`() {
        var elapsedMs = 1_000_000L
        var uptimeMs = 1_000_000L

        val initialTracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        val start = initialTracker.syncAndGetStartElapsedMs()
        assertEquals(1_000_000L, start)

        // Simulate 2 hours watching YouTube/Netflix (TV awake, both elapsed and uptime advance)
        val twoHoursMs = 2L * 60L * 60L * 1000L
        elapsedMs += twoHoursMs
        uptimeMs += twoHoursMs

        // Simulate Activity recreated on return to Halftone
        val recreatedTracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        val resumedStart = recreatedTracker.syncAndGetStartElapsedMs()
        assertEquals(start, resumedStart)
        assertEquals(7200L, recreatedTracker.elapsedSeconds(resumedStart))
    }

    @Test
    fun `brief screen off under 10 minutes does not reset session`() {
        var elapsedMs = 500_000L
        var uptimeMs = 500_000L
        val tracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        val start = tracker.syncAndGetStartElapsedMs()

        elapsedMs += 30L * 60L * 1000L
        uptimeMs += 30L * 60L * 1000L
        tracker.onScreenOff()

        // 5 minutes screen off
        elapsedMs += 5L * 60L * 1000L
        uptimeMs += 5L * 60L * 1000L
        val afterOn = tracker.onScreenOn()

        assertEquals(start, afterOn)
        assertEquals(35L * 60L, tracker.elapsedSeconds(afterOn))
    }

    @Test
    fun `screen off longer than 10 minutes resets session on screen on`() {
        var elapsedMs = 500_000L
        var uptimeMs = 500_000L
        val tracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        tracker.syncAndGetStartElapsedMs()

        elapsedMs += 60L * 60L * 1000L
        uptimeMs += 60L * 60L * 1000L
        tracker.onScreenOff()

        // 15 minutes screen off
        elapsedMs += 15L * 60L * 1000L
        uptimeMs += 15L * 60L * 1000L
        val afterOn = tracker.onScreenOn()

        assertEquals(elapsedMs, afterOn)
        assertEquals(0L, tracker.elapsedSeconds(afterOn))
    }

    @Test
    fun `deep sleep longer than 10 minutes resets session even without screen broadcast`() {
        var elapsedMs = 500_000L
        var uptimeMs = 500_000L
        val tracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        tracker.syncAndGetStartElapsedMs()

        // 30 minutes wall/elapsed time, only 1 minute CPU uptime -> 29 minutes deep sleep
        elapsedMs += 30L * 60L * 1000L
        uptimeMs += 1L * 60L * 1000L

        val afterWake = tracker.syncAndGetStartElapsedMs()
        assertEquals(elapsedMs, afterWake)
        assertEquals(0L, tracker.elapsedSeconds(afterWake))
    }

    @Test
    fun `device reboot resets session cleanly`() {
        var elapsedMs = 10_000_000L
        var uptimeMs = 10_000_000L
        val tracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        tracker.syncAndGetStartElapsedMs()

        // Reboot resets monotonic clocks to small values
        elapsedMs = 45_000L
        uptimeMs = 45_000L
        val afterReboot = tracker.syncAndGetStartElapsedMs()
        assertEquals(45_000L, afterReboot)
        assertEquals(0L, tracker.elapsedSeconds(afterReboot))
    }

    @Test
    fun `explicit reset starts a fresh session immediately`() {
        var elapsedMs = 1_000_000L
        var uptimeMs = 1_000_000L
        val tracker = WatchSessionTracker(
            context = context,
            elapsedRealtimeProvider = { elapsedMs },
            uptimeProvider = { uptimeMs },
        )
        tracker.syncAndGetStartElapsedMs()

        elapsedMs += 45L * 60L * 1000L
        uptimeMs += 45L * 60L * 1000L
        val resetStart = tracker.reset()
        assertEquals(elapsedMs, resetStart)
        assertEquals(0L, tracker.elapsedSeconds(resetStart))
    }
}
