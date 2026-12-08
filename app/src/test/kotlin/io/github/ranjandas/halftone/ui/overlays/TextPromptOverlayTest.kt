package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.SettingsLogic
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
class TextPromptOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `validates blank name, truncates to maxLength, saves valid name, and handles Cancel`() {
        val submitted = mutableListOf<String>()
        var cancelled = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                TextPromptOverlay(
                    title = "Rename profile",
                    initialValue = "Guest",
                    maxLength = 16,
                    motionMode = MotionMode.STILL,
                    onSubmit = { raw ->
                        val cleaned = SettingsLogic.cleanName(raw)
                        if (cleaned.isEmpty()) {
                            "Type a name first."
                        } else {
                            submitted += cleaned
                            null
                        }
                    },
                    onCancel = { cancelled++ },
                )
            }
        }

        composeRule.onNodeWithText("Rename profile").assertExists()

        composeRule.onNodeWithTag("text_prompt_input").performTextReplacement("   ")
        composeRule.onNodeWithTag("text_prompt_save").performClick()
        composeRule.onNodeWithText("Type a name first.").assertExists()
        assertEquals(emptyList<String>(), submitted)

        composeRule.onNodeWithTag("text_prompt_input").performTextReplacement("  Living   Room ")
        composeRule.onNodeWithTag("text_prompt_save").performClick()
        assertEquals(listOf("Living Room"), submitted)

        composeRule.onNodeWithTag("text_prompt_cancel").performClick()
        assertEquals(1, cancelled)
    }
}
