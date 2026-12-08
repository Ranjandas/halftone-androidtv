package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.ranjandas.halftone.core.ForecastData
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class AmbientOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `renders drifting clock, date, live weather line, hint, and exits on non-volume key press`() {
        var exited = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NIGHT_PAPER)
        val now = ZonedDateTime.of(2026, 12, 8, 21, 15, 0, 0, ZoneId.of("UTC"))
        val forecast = ForecastData(
            t = 18,
            c = "Clear",
            i = "sun",
            isDay = false,
            hi = 22,
            lo = 13,
            h = 60,
            w = 9,
            d = emptyList(),
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                AmbientOverlay(
                    now = now,
                    h24 = false,
                    unit = "C",
                    placeName = "Melbourne",
                    forecast = forecast,
                    showWeather = true,
                    nudgeDp = 42 to -18,
                    showHint = true,
                    onAnyInteraction = { exited++ },
                )
            }
        }

        composeRule.onNodeWithText("9").assertExists()
        composeRule.onNodeWithText("15").assertExists()
        composeRule.onNodeWithTag("ambient_date").assertExists()
        composeRule.onNodeWithText("18° · Clear in Melbourne").assertExists()
        composeRule.onNodeWithText("Ambient mode · press any button to return").assertExists()

        // Volume keys should not dismiss ambient mode
        composeRule.onNodeWithTag("ambient_overlay").performKeyInput {
            pressKey(Key.VolumeUp)
        }
        assertEquals(0, exited)

        // Any navigation / action key dismisses ambient mode
        composeRule.onNodeWithTag("ambient_overlay").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, exited)
    }

    @Test
    fun `hides weather row and bottom hint when disabled`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 9, 41, 0, 0, ZoneId.of("UTC"))

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                AmbientOverlay(
                    now = now,
                    h24 = true,
                    unit = "C",
                    placeName = "Melbourne",
                    forecast = null,
                    showWeather = true,
                    nudgeDp = 0 to 0,
                    showHint = false,
                )
            }
        }

        composeRule.onNodeWithText("09").assertExists()
        composeRule.onNodeWithText("41").assertExists()
        composeRule.onNodeWithTag("ambient_weather").assertDoesNotExist()
        composeRule.onNodeWithTag("ambient_hint").assertDoesNotExist()
    }
}
