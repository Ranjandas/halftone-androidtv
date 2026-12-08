package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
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
class BackupCompanionOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `displays QR code, URL, status, offline error, and Done action`() {
        var sessionUrl by mutableStateOf<String?>("http://192.168.1.44:45123/b/deadbeef12345678")
        var statusMsg by mutableStateOf<String?>(null)
        var errorMsg by mutableStateOf<String?>(null)
        var closedCount = 0

        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                BackupCompanionOverlay(
                    sessionUrl = sessionUrl,
                    statusMessage = statusMsg,
                    errorMessage = errorMsg,
                    motionMode = MotionMode.STILL,
                    onClose = { closedCount++ },
                )
            }
        }

        composeRule.onNodeWithTag("backup_companion_modal").assertExists()
        composeRule.onNodeWithTag("backup_qr_code")
            .assertExists()
            .assertContentDescriptionEquals("QR code for local backup and restore")
        composeRule.onNodeWithText("http://192.168.1.44:45123/b/deadbeef12345678").assertExists()
        composeRule.onNodeWithTag("backup_qr_status").assertExists()
        composeRule.onNodeWithText("Done").performClick()
        assertEquals(1, closedCount)

        composeRule.runOnIdle {
            statusMsg = "Settings loaded: 3 profiles"
        }
        composeRule.onNodeWithText("Settings loaded: 3 profiles").assertExists()

        // Offline / error state replaces QR block cleanly with Close button
        composeRule.runOnIdle {
            sessionUrl = null
            errorMsg = "Connect this TV to Wi-Fi or Ethernet first"
        }
        composeRule.onNodeWithTag("backup_qr_code").assertDoesNotExist()
        composeRule.onNodeWithTag("backup_qr_error").assertExists()
        composeRule.onNodeWithText("Connect this TV to Wi-Fi or Ethernet first").assertExists()
        composeRule.onNodeWithText("Close").performClick()
        assertEquals(2, closedCount)
    }
}
