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
    fun `ChristmasElfEngine moves sitting elves in lockstep with scrolling tiles and picks nearest tile if scrolled off`() {
        val engine = ChristmasElfEngine(Random(99))
        val initialLedges = listOf(
            ElfLedge("app_YouTube", left = 360f, right = 540f, top = 860f, anchorLeft = 360f),
            ElfLedge("app_Netflix", left = 560f, right = 740f, top = 860f, anchorLeft = 560f),
            ElfLedge("app_Disney", left = 760f, right = 940f, top = 860f, anchorLeft = 760f),
            ElfLedge("app_ABC", left = 960f, right = 1140f, top = 860f, anchorLeft = 960f),
        )
        engine.syncLedges(initialLedges)
        val pip = engine.elves[0]
        val holly = engine.elves[1]
        assertEquals("app_YouTube", pip.cardId)
        assertEquals("app_Disney", holly.cardId)
        val pipStartX = pip.x
        val hollyStartX = holly.x

        // Scroll the row left by 80px: both elves should shift left by exactly 80px in lockstep with their tiles.
        val scrolledLedges = initialLedges.map {
            it.copy(
                left = maxOf(it.left - 80f, 340f),
                right = it.right - 80f,
                anchorLeft = it.anchorLeft - 80f,
            )
        }
        engine.syncLedges(scrolledLedges)
        assertEquals(pipStartX - 80f, pip.x, 0.01f)
        assertEquals(hollyStartX - 80f, holly.x, 0.01f)

        // Remove Holly's tile (app_Disney) and verify Holly relocates to the nearest visible unoccupied tile (Netflix or ABC), not far-away YouTube.
        val withoutDisney = scrolledLedges.filterNot { it.id == "app_Disney" }
        engine.syncLedges(withoutDisney)
        assertTrue(
            "Expected Holly to relocate to nearest visible tile (app_Netflix or app_ABC), got ${holly.cardId}",
            holly.cardId == "app_Netflix" || holly.cardId == "app_ABC",
        )
    }

    @Test
    fun `ChristmasHomeEffectsOverlay animates focus star sparkles immediately even when pauseAnimation is true`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.CHRISTMAS)
        val engine = ChristmasElfEngine(Random(7))
        val ledges = listOf(ElfLedge("app_0", 120f, 300f, 820f))

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            TvStageLayout(palette = palette) {
                ChristmasHomeEffectsOverlay(
                    engine = engine,
                    ledgesProvider = { ledges },
                    motionMode = MotionMode.CALM,
                    pauseAnimation = true,
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(32L)
        composeRule.runOnIdle {
            engine.emitFocusSparkles(210f, 820f, 180f, palette.c3, palette.c1)
        }
        assertTrue("Expected particlesActive to become true immediately", engine.particlesActive)
        val initialY = engine.particles.first().y
        val initialLife = engine.particles.first().life

        // Advance just ~120ms (well inside the 400ms nav pause) and verify stars already moved & decayed smoothly
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.waitForIdle()
        val afterY = engine.particles.first().y
        val afterLife = engine.particles.first().life
        assertTrue(
            "Expected focus sparkles to animate immediately while pauseAnimation=true (initialY=$initialY, afterY=$afterY)",
            afterY < initialY,
        )
        assertTrue(
            "Expected focus sparkles life to decay smoothly (initialLife=$initialLife, afterLife=$afterLife)",
            afterLife < initialLife,
        )

        // Advance ~1s until all sparkles finish fading out cleanly
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.waitForIdle()
        assertTrue("Expected all focus sparkles to finish fading out", engine.particles.isEmpty())
        assertTrue("Expected particlesActive to return to false once faded", !engine.particlesActive)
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
