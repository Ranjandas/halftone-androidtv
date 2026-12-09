package io.github.ranjandas.halftone.home

import android.content.Context
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HomeTakeoverPolicyTest {

    @Test
    fun homeKeyDownLaunchesAndKeyUpConsumesWhenEnabled() {
        val down = HomeTakeoverPolicy.evaluateKeyEvent(
            keyCode = KeyEvent.KEYCODE_HOME,
            action = KeyEvent.ACTION_DOWN,
            overrideEnabled = true,
            pausedUntilMs = 0L,
            nowMs = 10_000L,
            lastLaunchMs = 0L,
        )
        assertEquals(HomeTakeoverPolicy.KeyAction.LAUNCH_HALFTONE, down)

        val up = HomeTakeoverPolicy.evaluateKeyEvent(
            keyCode = KeyEvent.KEYCODE_HOME,
            action = KeyEvent.ACTION_UP,
            overrideEnabled = true,
            pausedUntilMs = 0L,
            nowMs = 10_080L,
            lastLaunchMs = 10_000L,
        )
        assertEquals(HomeTakeoverPolicy.KeyAction.CONSUME_ONLY, up)
    }

    @Test
    fun homeKeyRespectsDisabledStatePauseWindowAndDebounce() {
        assertEquals(
            HomeTakeoverPolicy.KeyAction.PASS_THROUGH,
            HomeTakeoverPolicy.evaluateKeyEvent(
                keyCode = KeyEvent.KEYCODE_BACK,
                action = KeyEvent.ACTION_DOWN,
                overrideEnabled = true,
                pausedUntilMs = 0L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        assertEquals(
            HomeTakeoverPolicy.KeyAction.PASS_THROUGH,
            HomeTakeoverPolicy.evaluateKeyEvent(
                keyCode = KeyEvent.KEYCODE_HOME,
                action = KeyEvent.ACTION_DOWN,
                overrideEnabled = false,
                pausedUntilMs = 0L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        assertEquals(
            HomeTakeoverPolicy.KeyAction.PASS_THROUGH,
            HomeTakeoverPolicy.evaluateKeyEvent(
                keyCode = KeyEvent.KEYCODE_HOME,
                action = KeyEvent.ACTION_DOWN,
                overrideEnabled = true,
                pausedUntilMs = 20_000L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        // Debounce consumes without re-launching within 450ms
        assertEquals(
            HomeTakeoverPolicy.KeyAction.CONSUME_ONLY,
            HomeTakeoverPolicy.evaluateKeyEvent(
                keyCode = KeyEvent.KEYCODE_HOME,
                action = KeyEvent.ACTION_DOWN,
                overrideEnabled = true,
                pausedUntilMs = 0L,
                nowMs = 10_200L,
                lastLaunchMs = 10_000L,
            ),
        )
    }

    @Test
    fun windowTakeoverTargetsStockLaunchersOnlyAndRespectsPause() {
        assertTrue(
            HomeTakeoverPolicy.shouldTakeOverWindow(
                packageName = "com.google.android.apps.tv.launcherx",
                ownPackageName = "io.github.ranjandas.halftone",
                overrideEnabled = true,
                pausedUntilMs = 0L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        assertTrue(
            HomeTakeoverPolicy.shouldTakeOverWindow(
                packageName = "com.google.android.tvlauncher",
                ownPackageName = "io.github.ranjandas.halftone",
                overrideEnabled = true,
                pausedUntilMs = 0L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        assertFalse(
            HomeTakeoverPolicy.shouldTakeOverWindow(
                packageName = "com.google.android.youtube.tv",
                ownPackageName = "io.github.ranjandas.halftone",
                overrideEnabled = true,
                pausedUntilMs = 0L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        assertFalse(
            HomeTakeoverPolicy.shouldTakeOverWindow(
                packageName = "io.github.ranjandas.halftone",
                ownPackageName = "io.github.ranjandas.halftone",
                overrideEnabled = true,
                pausedUntilMs = 0L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
        assertFalse(
            HomeTakeoverPolicy.shouldTakeOverWindow(
                packageName = "com.google.android.apps.tv.launcherx",
                ownPackageName = "io.github.ranjandas.halftone",
                overrideEnabled = true,
                pausedUntilMs = 25_000L,
                nowMs = 10_000L,
                lastLaunchMs = 0L,
            ),
        )
    }

    @Test
    fun enabledAccessibilityServiceStringMatchesFullAndShortComponentNames() {
        val pkg = "io.github.ranjandas.halftone"
        val cls = "io.github.ranjandas.halftone.home.HalftoneHomeAccessibilityService"

        assertTrue(
            HomeTakeoverPolicy.isServiceListedInEnabledSetting(
                enabledServices = "com.other/.Service:$pkg/$cls",
                packageName = pkg,
                serviceClassName = cls,
            ),
        )
        assertTrue(
            HomeTakeoverPolicy.isServiceListedInEnabledSetting(
                enabledServices = "$pkg/.home.HalftoneHomeAccessibilityService",
                packageName = pkg,
                serviceClassName = cls,
            ),
        )
        assertFalse(
            HomeTakeoverPolicy.isServiceListedInEnabledSetting(
                enabledServices = "com.other/.Service",
                packageName = pkg,
                serviceClassName = cls,
            ),
        )
    }

    @Test
    fun preferencesPersistOverrideAndStockLauncherPause() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(HomeTakeoverPreferences.isOverrideEnabled(context))

        HomeTakeoverPreferences.setOverrideEnabled(context, false)
        assertFalse(HomeTakeoverPreferences.isOverrideEnabled(context))

        HomeTakeoverPreferences.setOverrideEnabled(context, true)
        assertTrue(HomeTakeoverPreferences.isOverrideEnabled(context))

        HomeTakeoverPreferences.pauseForStockLauncher(context, durationMs = 15_000L, nowMs = 5_000L)
        assertEquals(20_000L, HomeTakeoverPreferences.pausedUntilMs(context))

        HomeTakeoverPreferences.clearPause(context)
        assertEquals(0L, HomeTakeoverPreferences.pausedUntilMs(context))
    }
}
