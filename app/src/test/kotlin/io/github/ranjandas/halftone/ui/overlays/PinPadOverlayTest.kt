package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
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
class PinPadOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `validates wrong PIN, resets digits on failure, and accepts matching PIN via clicks`() {
        var accepted: String? = null
        var cancelled = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                PinPadOverlay(
                    sessionKey = "verify",
                    title = "PIN to open settings",
                    expectedPin = "2580",
                    motionMode = MotionMode.STILL,
                    onAccepted = { accepted = it },
                    onCancel = { cancelled++ },
                )
            }
        }

        composeRule.onNodeWithText("PIN to open settings").assertExists()

        // Wrong PIN clears digits and displays error
        listOf("1", "1", "1", "1").forEach { d ->
            composeRule.onNodeWithTag("pin_digit_$d").performClick()
        }
        composeRule.onNodeWithText("Wrong PIN. Try again.").assertExists()
        assertEquals(null, accepted)

        // Delete button removes last entered digit before 4th
        composeRule.onNodeWithTag("pin_digit_2").performClick()
        composeRule.onNodeWithTag("pin_digit_9").performClick()
        composeRule.onNodeWithTag("pin_delete").performClick()
        composeRule.onNodeWithTag("pin_digit_5").performClick()
        composeRule.onNodeWithTag("pin_digit_8").performClick()
        composeRule.onNodeWithTag("pin_digit_0").performClick()
        assertEquals("2580", accepted)

        composeRule.onNodeWithTag("pin_cancel").performClick()
        assertEquals(1, cancelled)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `accepts numeric keyboard input and resets cleanly on sessionKey change`() {
        var sessionKey by mutableStateOf("step1")
        var expected by mutableStateOf<String?>(null)
        val acceptedPins = mutableListOf<String>()
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                PinPadOverlay(
                    sessionKey = sessionKey,
                    title = if (expected == null) "Choose a 4-digit PIN" else "Enter it again",
                    expectedPin = expected,
                    wrongMessage = "That didn't match. Try again.",
                    motionMode = MotionMode.STILL,
                    onAccepted = { pin ->
                        acceptedPins += pin
                        if (expected == null) {
                            expected = pin
                            sessionKey = "step2"
                        }
                    },
                    onCancel = {},
                )
            }
        }

        composeRule.onNodeWithTag("pin_pad_overlay").performKeyInput {
            pressKey(Key.One)
            pressKey(Key.Two)
            pressKey(Key.Four)
            pressKey(Key.Backspace)
            pressKey(Key.Three)
            pressKey(Key.Four)
        }
        composeRule.waitForIdle()
        assertEquals(listOf("1234"), acceptedPins)
        composeRule.onNodeWithText("Enter it again").assertExists()

        // Confirmation mismatch shows confirmation error message
        composeRule.onNodeWithTag("pin_pad_overlay").performKeyInput {
            pressKey(Key.Nine)
            pressKey(Key.Nine)
            pressKey(Key.Nine)
            pressKey(Key.Nine)
        }
        composeRule.onNodeWithText("That didn't match. Try again.").assertExists()
    }
}
