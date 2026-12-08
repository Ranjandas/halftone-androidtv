package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class PinnedAppsOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `toggles pinned apps and handles Done`() {
        var pinned by mutableStateOf(listOf("YouTube"))
        var closed = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                PinnedAppsOverlay(
                    visibleAppNames = listOf("YouTube", "Netflix", "Plex"),
                    pinnedNames = pinned,
                    motionMode = MotionMode.STILL,
                    onTogglePin = { name ->
                        pinned = if (name in pinned) pinned - name else pinned + name
                    },
                    onClose = { closed++ },
                )
            }
        }

        composeRule.onNodeWithText("Pinned apps").assertExists()
        composeRule.onNodeWithText("Pinned").assertExists()

        composeRule.onNodeWithTag("pin_app_Netflix").performClick()
        assertEquals(listOf("YouTube", "Netflix"), pinned)

        composeRule.onNodeWithTag("pin_app_YouTube").performClick()
        assertEquals(listOf("Netflix"), pinned)

        composeRule.onNodeWithTag("pinned_apps_done").performClick()
        assertEquals(1, closed)
    }
}
