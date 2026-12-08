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
import io.github.ranjandas.halftone.data.AndroidAppEntry
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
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
class AddAppsOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `renders addable apps, triggers add callback, shows empty message, and closes on Done`() {
        var list by mutableStateOf(
            listOf(
                AndroidAppEntry("org.xbmc.kodi", "Kodi", isLeanback = true, iconDrawable = null),
                AndroidAppEntry("org.videolan.vlc", "VLC", isLeanback = true, iconDrawable = null),
            ),
        )
        val added = mutableListOf<String>()
        var closed = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                AddAppsOverlay(
                    addableApps = list,
                    iconPrinter = HalftoneIconPrinter(),
                    motionMode = MotionMode.STILL,
                    onAddApp = { app ->
                        added += app.label
                        list = list.filterNot { it.packageName == app.packageName }
                    },
                    onClose = { closed++ },
                )
            }
        }

        composeRule.onNodeWithText("Add an app").assertExists()
        composeRule.onNodeWithTag("add_app_org.xbmc.kodi").performClick()
        assertEquals(listOf("Kodi"), added)

        composeRule.onNodeWithTag("add_app_org.videolan.vlc").performClick()
        assertEquals(listOf("Kodi", "VLC"), added)

        composeRule.onNodeWithText("Every installed app is on your row already.").assertExists()
        composeRule.onNodeWithTag("add_apps_done").performClick()
        assertEquals(1, closed)
    }
}
