package io.github.ranjandas.halftone.ui

import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.ranjandas.halftone.core.FallMotion
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternResolver
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.ResolvedPattern
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.components.HalftoneIcons
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import io.github.ranjandas.halftone.ui.wallpaper.BlobAnimator
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperState
import io.github.ranjandas.halftone.ui.wallpaper.buildInverseScreenBitmap
import io.github.ranjandas.halftone.ui.wallpaper.HalftoneWallpaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ThemeAndWallpaperTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `blob animator handles STILL, CALM and EINK discrete steps`() {
        val stillA = BlobAnimator.evaluateBlobs(0f, MotionMode.STILL)
        val stillB = BlobAnimator.evaluateBlobs(12f, MotionMode.STILL)
        assertEquals(stillA, stillB)

        val calm0 = BlobAnimator.evaluateBlobs(0f, MotionMode.CALM)
        val calmMid = BlobAnimator.evaluateBlobs(17f, MotionMode.CALM)
        assertNotEquals(calm0[0], calmMid[0])

        // E-ink steps quantizes continuous time into 14 discrete frames
        val einkSamples = (0 until 100).map { i ->
            BlobAnimator.evaluateBlobs(i * 0.1f, MotionMode.EINK)[0]
        }.distinct()
        assertTrue("Expected discrete stepped frames for EINK, got ${einkSamples.size}", einkSamples.size in 3..14)
    }

    @Test
    fun `falling motion calculates rain, storm and snow offsets`() {
        assertEquals(0f, BlobAnimator.evaluateFallOffset(1f, FallMotion.RAIN, MotionMode.STILL), 0.001f)
        assertEquals(0f, BlobAnimator.evaluateFallOffset(1f, FallMotion.NONE, MotionMode.CALM), 0.001f)
        val rainOffsets = (0 until 16).map { i ->
            BlobAnimator.evaluateFallOffset(i * 0.1f, FallMotion.RAIN, MotionMode.CALM)
        }.distinct()
        assertEquals(listOf(0f, 14f, 28f, 42f), rainOffsets.sorted())
    }

    @Test
    fun `renderer kind selects AGSL on API 33+ and Canvas GPU on API 26-32`() {
        assertEquals(WallpaperRendererKind.AGSL_SHADER, WallpaperRendererKind.forSdk(Build.VERSION_CODES.TIRAMISU))
        assertEquals(WallpaperRendererKind.HARDWARE_CANVAS, WallpaperRendererKind.forSdk(Build.VERSION_CODES.R))
        assertEquals(WallpaperRendererKind.HARDWARE_CANVAS, WallpaperRendererKind.forSdk(Build.VERSION_CODES.O))
    }

    @Test
    fun `inverse screen bitmap builds for tileable patterns and skips smooth`() {
        val paper = HalftoneThemes.NEWSPRINT.paperArgb
        assertNotNull(buildInverseScreenBitmap(WallpaperPattern.DOTS, 8f, paper))
        assertNotNull(buildInverseScreenBitmap(WallpaperPattern.LINES, 8f, paper))
        assertNotNull(buildInverseScreenBitmap(WallpaperPattern.HATCH, 8f, paper))
        assertNotNull(buildInverseScreenBitmap(WallpaperPattern.DITHER, 8f, paper))
        assertNotNull(buildInverseScreenBitmap(WallpaperPattern.STIPPLE, 8f, paper))
        assertNull(buildInverseScreenBitmap(WallpaperPattern.NONE, 8f, paper))
        assertNull(buildInverseScreenBitmap(WallpaperPattern.RIPPLE, 8f, paper))
    }

    @Test
    fun `all 21 halftone icons and timer resolve`() {
        assertEquals(21, HalftoneIcons.ALL_KEYS.size)
        for (key in HalftoneIcons.ALL_KEYS + "timer") {
            assertNotNull("Missing icon $key", HalftoneIcons.byKey(key))
        }
        assertEquals("sun", HalftoneIcons.weatherIconKey("sun", isDay = true))
        assertEquals("moon", HalftoneIcons.weatherIconKey("sun", isDay = false))
        assertEquals("pc", HalftoneIcons.weatherIconKey("pc", isDay = true))
        assertEquals("moon_cloud", HalftoneIcons.weatherIconKey("pc", isDay = false))
        assertEquals("rain", HalftoneIcons.weatherIconKey("rain", isDay = false))
    }

    @Test
    fun `TvStageLayout renders wallpaper and focusable tile`() {
        var clicked = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.RISO)
        val wpState = WallpaperState(
            theme = HalftoneThemes.RISO,
            resolvedPattern = ResolvedPattern(WallpaperPattern.DOTS, 15f, FallMotion.NONE),
            patternSize = PatternSize.FINE,
            motionMode = MotionMode.STILL,
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HalftoneWallpaper(
                    state = wpState,
                    rendererOverride = WallpaperRendererKind.HARDWARE_CANVAS,
                )
                HalftoneFocusable(
                    onClick = { clicked++ },
                    modifier = Modifier
                        .padding(32.dp)
                        .testTag("tile"),
                ) {
                    Text("YouTube")
                }
            }
        }

        composeRule.onNodeWithText("YouTube").assertExists()
        composeRule.onNodeWithTag("tile").performClick()
        assertEquals(1, clicked)
    }

    @Test
    fun `weather pattern resolves day night and precipitation states`() {
        val dayClear = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "sun", isDay = true)
        assertEquals(WallpaperPattern.DOTS, dayClear.pattern)
        assertEquals(FallMotion.NONE, dayClear.fall)

        val nightClear = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "sun", isDay = false)
        assertEquals(WallpaperPattern.RIPPLE, nightClear.pattern)
        assertEquals(FallMotion.NONE, nightClear.fall)

        val rain = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "rain", isDay = true)
        assertEquals(WallpaperPattern.LINES, rain.pattern)
        assertEquals(72f, rain.rotationDeg, 0.001f)
        assertEquals(FallMotion.RAIN, rain.fall)

        val storm = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "storm", isDay = false)
        assertEquals(WallpaperPattern.LINES, storm.pattern)
        assertEquals(FallMotion.STORM, storm.fall)

        val snow = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "snow", isDay = true)
        assertEquals(WallpaperPattern.DITHER, snow.pattern)
        assertEquals(FallMotion.SNOW, snow.fall)
    }

    @Test
    fun `HalftoneWallpaper handles weather crossfade nonce in CALM and STILL modes`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.SEAGLASS)
        var motionMode by mutableStateOf(MotionMode.CALM)
        var resolvedPattern by mutableStateOf(
            PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "sun", isDay = true),
        )
        var fadeNonce by mutableIntStateOf(0)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HalftoneWallpaper(
                    state = WallpaperState(
                        theme = HalftoneThemes.SEAGLASS,
                        resolvedPattern = resolvedPattern,
                        patternSize = PatternSize.FINE,
                        motionMode = motionMode,
                    ),
                    weatherFadeNonce = fadeNonce,
                    rendererOverride = WallpaperRendererKind.HARDWARE_CANVAS,
                )
            }
        }

        // Crossfade from clear day -> falling rain in CALM mode without autoAdvance hanging
        composeRule.mainClock.advanceTimeBy(32L)
        composeRule.runOnUiThread {
            resolvedPattern = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "rain", isDay = true)
            fadeNonce = 1
        }
        composeRule.mainClock.advanceTimeBy(950L)
        composeRule.mainClock.advanceTimeBy(950L)

        // Immediate snap to clear night ripples in STILL mode
        composeRule.runOnUiThread {
            motionMode = MotionMode.STILL
            resolvedPattern = PatternResolver.resolvePattern(WallpaperPattern.WEATHER, "sun", isDay = false)
            fadeNonce = 2
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }
}
