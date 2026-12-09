package io.github.ranjandas.halftone.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.ranjandas.halftone.core.FallMotion
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.RecentEntry
import io.github.ranjandas.halftone.core.ResolvedPattern
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import io.github.ranjandas.halftone.ui.wallpaper.HalftoneWallpaper
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class ChristmasAndEinkThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ChristmasElfEngine paces roams calmly around once per minute and transitions cleanly`() {
        assertTrue(ChristmasElfEngine.MIN_REST_SEC >= 45f)
        val engine = ChristmasElfEngine(Random(42))
        val ledges = listOf(
            ElfLedge("recent_0", 120f, 390f, 640f),
            ElfLedge("recent_1", 460f, 730f, 640f),
            ElfLedge("app_0", 120f, 250f, 860f),
        )
        engine.syncLedges(ledges)
        val elf0 = engine.elves[0]
        val startCard = elf0.cardId
        assertEquals(ElfState.SIT, elf0.state)

        // Advance past initial calm sit timer until elf stands & walks, then tumbles and lands
        var sawWalk = false
        var sawFall = false
        var sawLand = false
        repeat(1200) {
            engine.step(0.05f, ledges, isStill = false, goldColor = Color(0xFFCF9A3C))
            when (elf0.state) {
                ElfState.WALK -> sawWalk = true
                ElfState.FALL -> sawFall = true
                ElfState.LAND -> sawLand = true
                ElfState.SIT -> Unit
            }
        }

        assertTrue("Expected elf to stand and walk along card edge", sawWalk)
        assertTrue("Expected elf to step off and tumble in arc", sawFall)
        assertTrue("Expected elf to land on destination card", sawLand)
        assertNotEquals("Expected elf to relocate to a different card", startCard, elf0.cardId)
    }

    @Test
    fun `HomeScreen and HalftoneWallpaper render cleanly in Christmas theme with Merry Christmas greeting`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.CHRISTMAS)
        val now = ZonedDateTime.of(2026, 12, 25, 9, 10, 0, 0, ZoneId.of("UTC"))
        val nowMs = now.toInstant().toEpochMilli()
        val settings = ProfileSettings(
            theme = HalftoneThemes.CHRISTMAS.id,
            motion = MotionMode.STILL.id,
            order = listOf("YouTube", "Netflix", "Prime Video"),
            row = "recent",
            recent = listOf(RecentEntry("YouTube", nowMs - 180_000L)),
        )
        val wpState = WallpaperState(
            theme = HalftoneThemes.CHRISTMAS,
            resolvedPattern = ResolvedPattern(WallpaperPattern.DOTS, 15f, FallMotion.NONE),
            patternSize = PatternSize.FINE,
            motionMode = MotionMode.STILL,
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HalftoneWallpaper(state = wpState, rendererOverride = WallpaperRendererKind.HARDWARE_CANVAS)
                HomeScreen(
                    settings = settings,
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 60L,
                    initialFocusToken = 0,
                    onOpenApp = {},
                    onStartMove = {},
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ -> },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Merry Christmas").assertExists()
        composeRule.onNodeWithTag("edition_header").assertExists()
        composeRule.onNodeWithTag("first_row_YouTube").assertExists()
        val hintsBottom = composeRule.onNodeWithTag("remote_hints").fetchSemanticsNode().boundsInRoot.bottom
        assertTrue("Expected Christmas Home hints within 1080p, got $hintsBottom", hintsBottom <= 1080f)
    }

    @Test
    fun `HomeScreen and HalftoneWallpaper render cleanly in pure grayscale E-Ink theme`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.EINK)
        val now = ZonedDateTime.of(2026, 12, 8, 9, 10, 0, 0, ZoneId.of("UTC"))
        val settings = ProfileSettings(
            theme = HalftoneThemes.EINK.id,
            motion = MotionMode.STILL.id,
            order = listOf("YouTube", "Netflix"),
        )
        val wpState = WallpaperState(
            theme = HalftoneThemes.EINK,
            resolvedPattern = ResolvedPattern(WallpaperPattern.DOTS, 15f, FallMotion.NONE),
            patternSize = PatternSize.FINE,
            motionMode = MotionMode.STILL,
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HalftoneWallpaper(state = wpState, rendererOverride = WallpaperRendererKind.HARDWARE_CANVAS)
                HomeScreen(
                    settings = settings,
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 60L,
                    initialFocusToken = 0,
                    onOpenApp = {},
                    onStartMove = {},
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ -> },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Good morning").assertExists()
        composeRule.onNodeWithTag("app_tile_YouTube").assertExists()
    }
}
