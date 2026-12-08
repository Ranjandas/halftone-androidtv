package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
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
class CalendarLinkOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `validates URL, normalizes webcal, clears when empty, and handles Remove and Cancel`() {
        val savedUrls = mutableListOf<String>()
        var removedCount = 0
        var closedCount = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                CalendarLinkOverlay(
                    currentUrl = "https://initial.example/cal.ics",
                    motionMode = MotionMode.STILL,
                    onSave = { savedUrls += it },
                    onRemove = { removedCount++ },
                    onClose = { closedCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Calendar line").assertExists()

        // Invalid link shows inline validation error and does not save
        composeRule.onNodeWithTag("calendar_url_input").performTextReplacement("ftp://bad/cal.ics")
        composeRule.onNodeWithTag("calendar_save").performClick()
        composeRule.onNodeWithText(
            "That doesn't look like a web link. It should start with https:// or webcal://",
        ).assertExists()
        assertEquals(emptyList<String>(), savedUrls)

        // webcal:// normalizes to https://
        composeRule.onNodeWithTag("calendar_url_input")
            .performTextReplacement("webcal://calendar.example/secret.ics")
        composeRule.onNodeWithTag("calendar_save").performClick()
        assertEquals(listOf("https://calendar.example/secret.ics"), savedUrls)

        // Empty input saves ""
        composeRule.onNodeWithTag("calendar_url_input").performTextReplacement("   ")
        composeRule.onNodeWithTag("calendar_save").performClick()
        assertEquals(listOf("https://calendar.example/secret.ics", ""), savedUrls)

        // Remove and Cancel invoke callbacks
        composeRule.onNodeWithTag("calendar_remove").performClick()
        assertEquals(1, removedCount)

        composeRule.onNodeWithTag("calendar_cancel").performClick()
        assertEquals(1, closedCount)
    }
}
