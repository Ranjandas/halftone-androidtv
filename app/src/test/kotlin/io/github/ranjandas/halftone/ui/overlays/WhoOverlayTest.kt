package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.defaultProfiles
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
class WhoOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `displays profiles and notifies when a profile is selected`() {
        val profiles = defaultProfiles()
        var selected: ProfileInfo? = null
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                WhoOverlay(
                    profiles = profiles,
                    currentProfileId = "you",
                    motionMode = MotionMode.STILL,
                    onSelectProfile = { selected = it },
                )
            }
        }

        composeRule.onNodeWithText("Who's watching?").assertExists()
        composeRule.onNodeWithText("You").assertExists()
        composeRule.onNodeWithText("Guest").assertExists()
        composeRule.onNodeWithText("Kids").assertExists()

        composeRule.onNodeWithTag("who_profile_kids").performClick()
        assertEquals("kids", selected?.id)
    }
}
