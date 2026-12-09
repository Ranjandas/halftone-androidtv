package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PlaceResult
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class PlacePickerOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `searches, focuses first result after IME submit, detects via IP, and picks a location`() {
        var pickedPlace: PlaceResult? = null
        var closed = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                PlacePickerOverlay(
                    currentPlaceName = "Melbourne",
                    motionMode = MotionMode.STILL,
                    onSearch = { q ->
                        listOf(PlaceResult(name = q, detail = "Victoria, Australia", lat = -37.81, lon = 144.96))
                    },
                    onDetect = {
                        PlaceResult(name = "Hobart", detail = "Tasmania, Australia", lat = -42.88, lon = 147.33)
                    },
                    onPickPlace = { pickedPlace = it },
                    onClose = { closed++ },
                )
            }
        }

        composeRule.onNodeWithText("Weather location").assertExists()
        composeRule.onNodeWithText("Now: Melbourne").assertExists()

        composeRule.onNodeWithTag("place_query_input").performTextInput("Geelong")
        composeRule.onNodeWithTag("place_query_input").performImeAction()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("place_result_0").assertExists().assertIsFocused()
        composeRule.onNodeWithText("Victoria, Australia").assertExists()

        composeRule.onNodeWithTag("place_detect_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("place_result_0").assertIsFocused().performClick()
        assertEquals("Hobart", pickedPlace?.name)

        composeRule.onNodeWithTag("place_done_btn").performClick()
        assertEquals(1, closed)
    }
}
