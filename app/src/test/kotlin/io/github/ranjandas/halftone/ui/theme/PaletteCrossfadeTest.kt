package io.github.ranjandas.halftone.ui.theme

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import io.github.ranjandas.halftone.core.HalftoneThemes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class PaletteCrossfadeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `theme switch in TvStageLayout recomposes content once across the 600ms GPU crossfade`() {
        var currentTheme by mutableStateOf(HalftoneThemes.CHRISTMAS)
        var childCompositions = 0
        var lastSeenThemeId = ""

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val palette = rememberAnimatedHalftonePalette(currentTheme)
            TvStageLayout(
                palette = palette,
                animatePaletteTransition = true,
            ) {
                val localPalette = LocalHalftonePalette.current
                childCompositions++
                lastSeenThemeId = localPalette.themeId
                Text(text = localPalette.themeName)
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        val baselineCompositions = childCompositions
        assertEquals(HalftoneThemes.CHRISTMAS.id, lastSeenThemeId)

        // Switch theme from Christmas -> Night paper and step across the full 600ms crossfade
        composeRule.runOnIdle {
            currentTheme = HalftoneThemes.NIGHT_PAPER
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        assertEquals(HalftoneThemes.NIGHT_PAPER.id, lastSeenThemeId)
        val afterSwitchCompositions = childCompositions
        assertEquals(
            "Expected a single recomposition on theme switch, not per-frame recompositions",
            baselineCompositions + 1,
            afterSwitchCompositions,
        )

        // Advance through the rest of the 600ms fade and verify zero additional child recompositions
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        assertEquals(
            "Expected zero additional child recompositions during GPU crossfade frames",
            afterSwitchCompositions,
            childCompositions,
        )
    }

    @Test
    fun `Still mode disables palette crossfade and switches theme in a single composition`() {
        var currentTheme by mutableStateOf(HalftoneThemes.NEWSPRINT)
        var childCompositions = 0

        composeRule.setContent {
            val palette = rememberAnimatedHalftonePalette(currentTheme)
            TvStageLayout(
                palette = palette,
                animatePaletteTransition = false,
            ) {
                val localPalette = LocalHalftonePalette.current
                childCompositions++
                Text(text = localPalette.themeName)
            }
        }

        composeRule.waitForIdle()
        val baseline = childCompositions

        composeRule.runOnIdle {
            currentTheme = HalftoneThemes.RISO
        }
        composeRule.waitForIdle()
        assertEquals(baseline + 1, childCompositions)
    }
}
