package io.github.ranjandas.halftone.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import io.github.ranjandas.halftone.core.DailyForecast
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.ForecastData
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.RecentEntry
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.SunTimes
import io.github.ranjandas.halftone.core.TvInputItem
import io.github.ranjandas.halftone.core.WeatherCache
import io.github.ranjandas.halftone.data.WeatherUiState
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `renders Morning edition, clock, weather placeholder, apps and settings tile`() {
        var openedApp: String? = null
        var openedSettings = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val settings = ProfileSettings(
            order = listOf("YouTube", "Netflix", "Plex"),
            hidden = listOf("Plex"),
        )
        val now = ZonedDateTime.of(2026, 12, 8, 9, 41, 0, 0, ZoneId.of("UTC"))

        composeRule.setContent {
            TvStageLayout(palette = palette) {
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
                    sessionSeconds = 125L,
                    initialFocusToken = 0,
                    onOpenApp = { openedApp = it },
                    onStartMove = {},
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ -> },
                    onOpenSettings = { openedSettings++ },
                    onOpenProfiles = {},
                )
            }
        }

        composeRule.onNodeWithText("The Living Room").assertExists()
        composeRule.onNodeWithText("Good morning").assertExists()
        composeRule.onNodeWithText("Melbourne").assertExists()
        composeRule.onNodeWithText("0:02:05").assertExists()
        composeRule.onNodeWithText("Arrows move · OK opens · Hold OK moves or hides").assertExists()

        // Hidden tile "Plex" should not appear
        composeRule.onNodeWithTag("app_tile_Plex").assertDoesNotExist()
        composeRule.onNodeWithTag("app_tile_YouTube").performScrollTo().performClick()
        assertEquals("YouTube", openedApp)

        composeRule.onNodeWithTag("settings_tile").performScrollTo().performClick()
        assertEquals(1, openedSettings)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `M key enters move mode and arrow keys reorder or hide tile`() {
        var settingsState by mutableStateOf(ProfileSettings(order = listOf("YouTube", "Netflix")))
        var movingTile by mutableStateOf<String?>(null)
        val palette = HalftoneColors.fromTheme(HalftoneThemes.SEAGLASS)
        val now = ZonedDateTime.of(2026, 12, 8, 14, 0, 0, 0, ZoneId.of("UTC"))

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = settingsState,
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = movingTile,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 10L,
                    initialFocusToken = 1,
                    onOpenApp = {},
                    onStartMove = { movingTile = it },
                    onMoveStep = { name, dir ->
                        settingsState = settingsState.copy(
                            order = SettingsLogic.moveTile(settingsState.order, settingsState.hidden, name, dir),
                        )
                    },
                    onEndMove = { name, hide ->
                        movingTile = null
                        if (hide) {
                            settingsState = settingsState.copy(hidden = settingsState.hidden + name)
                        }
                    },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        val yt = composeRule.onNodeWithTag("app_tile_YouTube")
        yt.performScrollTo()
        yt.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        yt.performKeyInput { pressKey(Key.M) }
        composeRule.waitForIdle()
        assertEquals("YouTube", movingTile)

        yt.performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        assertEquals(listOf("Netflix", "YouTube"), settingsState.order)

        composeRule.onNodeWithTag("app_tile_YouTube").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        assertEquals(null, movingTile)
        assertTrue("YouTube" in settingsState.hidden)
    }

    @Test
    fun `renders live weather forecast card and 5-day strip`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 9, 41, 0, 0, ZoneId.of("UTC"))
        val forecast = ForecastData(
            t = 22,
            c = "Partly cloudy",
            i = "pc",
            isDay = true,
            hi = 25,
            lo = 14,
            h = 57,
            w = 14,
            d = listOf(
                DailyForecast("sun", 27, 15, "2026-12-09"),
                DailyForecast("rain", 19, 12, "2026-12-10"),
            ),
        )
        val cache = WeatherCache("-37.81,144.96", now.toInstant().toEpochMilli(), forecast)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = ProfileSettings(order = listOf("YouTube")),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    weatherState = WeatherUiState(cache = cache),
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 0L,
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

        composeRule.onNodeWithText("22°").assertExists()
        composeRule.onNodeWithText("Partly cloudy").assertExists()
        composeRule.onNodeWithText("H 25°  L 14°").assertExists()
        composeRule.onNodeWithText("Humidity 57%").assertExists()
        composeRule.onNodeWithText("Wind 14 km/h").assertExists()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com").assertExists()
    }

    @Test
    fun `renders Morning edition sunset and calendar line and uses sunToday for preview`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneId.of("UTC"))
        val sun = SunTimes(riseMinutes = 360, setMinutes = 1200)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = ProfileSettings(order = listOf("YouTube")),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    sunToday = sun,
                    sunsetText = "8:26 pm",
                    calendarLine = "6:30 pm · Dinner",
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = DayPart.DAWN,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 0L,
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

        composeRule.onNodeWithTag("edition_calendar").assertExists()
        composeRule.onNodeWithText("6:30 pm · Dinner").assertExists()
        composeRule.onNodeWithTag("edition_sunset").assertExists()
        composeRule.onNodeWithText("Sunset 8:26 pm").assertExists()
        // Dawn midpoint with sunrise=6:00am, sunset=8:00pm is 6:38 AM
        composeRule.onNodeWithText("6").assertExists()
        composeRule.onNodeWithText("38").assertExists()
    }

    @Test
    fun `renders First row for Recent, Pinned, and hides when Off`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneId.of("UTC"))
        val nowMs = now.toInstant().toEpochMilli()
        var openedFromFirstRow: String? = null
        var settingsState by mutableStateOf(
            ProfileSettings(
                order = listOf("YouTube", "Netflix", "Plex", "Spotify", "Browser"),
                row = "recent",
                recent = listOf(RecentEntry("YouTube", nowMs - 12 * 60_000L)),
                pinned = listOf("Netflix"),
            ),
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = settingsState,
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 0L,
                    initialFocusToken = 0,
                    onOpenApp = { openedFromFirstRow = it },
                    onStartMove = {},
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ -> },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        composeRule.onNodeWithTag("first_row_heading").performScrollTo()
        composeRule.onNodeWithText("Recent apps").assertExists()
        composeRule.onNodeWithTag("first_row_YouTube").performScrollTo().performClick()
        assertEquals("YouTube", openedFromFirstRow)
        composeRule.onNodeWithText("12 min ago").assertExists()

        // Switch to Pinned mode -> shows Pinned heading & Netflix poster card
        composeRule.runOnIdle { settingsState = settingsState.copy(row = "pinned") }
        composeRule.onNodeWithTag("first_row_heading").performScrollTo().assertTextEquals("Pinned")
        composeRule.onNodeWithTag("first_row_Netflix").assertExists()

        // Switch to Off -> First row hidden
        composeRule.runOnIdle { settingsState = settingsState.copy(row = "off") }
        composeRule.onNodeWithTag("first_row_heading").assertDoesNotExist()
    }

    @Test
    fun `applies pixelShiftOffset without disrupting interactions`() {
        var clicked = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 22, 15, 0, 0, ZoneId.of("UTC"))

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = ProfileSettings(order = listOf("YouTube")),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    pixelShiftOffset = 4 to -4,
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 7300L,
                    initialFocusToken = 0,
                    onOpenApp = { clicked++ },
                    onStartMove = {},
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ -> },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        composeRule.onNodeWithText("Time for a break?").assertExists()
        composeRule.onNodeWithTag("app_tile_YouTube").performScrollTo().performClick()
        assertEquals(1, clicked)
        composeRule.onNodeWithTag("inputs_heading").assertDoesNotExist()
    }

    @Test
    fun `renders Inputs row when TV inputs exist and invokes onOpenInput`() {
        var switched: TvInputItem? = null
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneId.of("UTC"))
        val inputs = listOf(
            TvInputItem("id/hdmi1", "HDMI:1", "HDMI 1", "PlayStation 5"),
            TvInputItem("id/hdmi2", "HDMI:2", "HDMI 2", "No signal"),
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = ProfileSettings(order = listOf("YouTube")),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    tvInputs = inputs,
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 0L,
                    initialFocusToken = 0,
                    onOpenApp = {},
                    onOpenInput = { switched = it },
                    onStartMove = {},
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ -> },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        composeRule.onNodeWithTag("inputs_heading").performScrollTo().assertExists()
        composeRule.onNodeWithText("HDMI 1").assertExists()
        composeRule.onNodeWithText("PlayStation 5").assertExists()
        composeRule.onNodeWithText("HDMI 2").assertExists()
        composeRule.onNodeWithText("No signal").assertExists()
        composeRule.onNodeWithTag("input_tile_HDMI:1").performScrollTo().performClick()
        assertEquals("id/hdmi1", switched?.id)
    }

    @Test
    fun `populated Recent apps, 5-day weather, edition header, apps and hints all fit within 1080p without clipping`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 9, 10, 0, 0, ZoneId.of("UTC"))
        val nowMs = now.toInstant().toEpochMilli()
        val forecast = ForecastData(
            t = 14,
            c = "Partly cloudy",
            i = "pc",
            isDay = true,
            hi = 20,
            lo = 11,
            h = 61,
            w = 13,
            d = listOf(
                DailyForecast("rain", 21, 13, "2026-12-10"),
                DailyForecast("cloud", 22, 14, "2026-12-11"),
                DailyForecast("sun", 36, 14, "2026-12-12"),
                DailyForecast("sun", 35, 21, "2026-12-13"),
                DailyForecast("rain", 23, 16, "2026-12-14"),
            ),
        )
        val cache = WeatherCache("-37.81,144.96", nowMs, forecast)
        val settings = ProfileSettings(
            order = listOf("YouTube", "Netflix", "Prime Video", "Disney+", "SmartTube"),
            row = "recent",
            recent = listOf(
                RecentEntry("SmartTube", nowMs - 240_000L),
                RecentEntry("YouTube", nowMs - 600_000L),
            ),
            motion = "still",
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = settings,
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    weatherState = WeatherUiState(cache = cache),
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 180L,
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
        val editionBounds = composeRule.onNodeWithTag("edition_header").fetchSemanticsNode().boundsInRoot
        val weatherBounds = composeRule.onNodeWithTag("weather_card").fetchSemanticsNode().boundsInRoot
        val recentBounds = composeRule.onNodeWithTag("first_row_SmartTube").fetchSemanticsNode().boundsInRoot
        val appBounds = composeRule.onNodeWithTag("app_tile_YouTube").fetchSemanticsNode().boundsInRoot
        val hintsBounds = composeRule.onNodeWithTag("remote_hints").fetchSemanticsNode().boundsInRoot

        assertTrue("Expected edition_header top >= 0f, got ${editionBounds.top}", editionBounds.top >= 0f)
        assertTrue("Expected weather_card inside 1080p, got ${weatherBounds.top}..${weatherBounds.bottom}", weatherBounds.top >= 0f && weatherBounds.bottom <= 1080f)
        assertTrue("Expected Recent card inside 1080p, got ${recentBounds.top}..${recentBounds.bottom}", recentBounds.top >= 0f && recentBounds.bottom <= 1080f)
        assertTrue("Expected App tile inside 1080p, got ${appBounds.top}..${appBounds.bottom}", appBounds.top >= 0f && appBounds.bottom <= 1080f)
        assertTrue("Expected remote_hints bottom <= 1080f, got ${hintsBounds.bottom}", hintsBounds.bottom <= 1080f)

        composeRule.onNodeWithTag("app_tile_YouTube").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        val editionAfterAppFocus = composeRule.onNodeWithTag("edition_header").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected edition_header top >= 0f when Apps focused, got ${editionAfterAppFocus.top}", editionAfterAppFocus.top >= 0f)
    }

    @Test
    fun `moving focus down to Inputs and back up to profile chip returns edition header to top`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 9, 10, 0, 0, ZoneId.of("UTC"))
        val nowMs = now.toInstant().toEpochMilli()
        val forecast = ForecastData(
            t = 14,
            c = "Partly cloudy",
            i = "pc",
            isDay = true,
            hi = 20,
            lo = 11,
            h = 61,
            w = 13,
            d = listOf(
                DailyForecast("rain", 21, 13, "2026-12-10"),
                DailyForecast("cloud", 22, 14, "2026-12-11"),
                DailyForecast("sun", 36, 14, "2026-12-12"),
                DailyForecast("sun", 35, 21, "2026-12-13"),
                DailyForecast("rain", 23, 16, "2026-12-14"),
            ),
        )
        val cache = WeatherCache("-37.81,144.96", nowMs, forecast)
        val settings = ProfileSettings(
            order = listOf("YouTube", "Netflix", "Prime Video", "Disney+", "SmartTube"),
            row = "recent",
            recent = listOf(RecentEntry("SmartTube", nowMs - 240_000L)),
            motion = "still",
        )
        val inputs = listOf(TvInputItem("id/hdmi1", "HDMI:1", "HDMI 1", "Console"))

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = settings,
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    weatherState = WeatherUiState(cache = cache),
                    tvInputs = inputs,
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = null,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 180L,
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

        val inputTile = composeRule.onNodeWithTag("input_tile_HDMI:1")
        inputTile.performScrollTo()
        inputTile.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_chip").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()

        val editionBounds = composeRule.onNodeWithTag("edition_header").fetchSemanticsNode().boundsInRoot
        val weatherBounds = composeRule.onNodeWithTag("weather_card").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected edition_header restored to top >= 0f, got ${editionBounds.top}", editionBounds.top >= 0f)
        assertTrue("Expected weather_card restored to top >= 0f, got ${weatherBounds.top}", weatherBounds.top >= 0f)
    }

    @Test
    fun `hold OK on an app tile starts arrange mode without launching the app`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val now = ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneId.of("UTC"))
        var openedApp: String? = null
        var movingTile by mutableStateOf<String?>(null)
        var endMoveCount = 0

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                HomeScreen(
                    settings = ProfileSettings(order = listOf("YouTube", "Netflix"), row = "off"),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    placeName = "Melbourne",
                    installedApps = emptyList(),
                    iconPrinter = HalftoneIconPrinter(),
                    movingTile = movingTile,
                    previewPart = null,
                    previewLate = false,
                    now = now,
                    sessionSeconds = 0L,
                    initialFocusToken = 0,
                    onOpenApp = { openedApp = it },
                    onStartMove = { movingTile = it },
                    onMoveStep = { _, _ -> },
                    onEndMove = { _, _ ->
                        endMoveCount++
                        movingTile = null
                    },
                    onOpenSettings = {},
                    onOpenProfiles = {},
                )
            }
        }

        val tile = composeRule.onNodeWithTag("app_tile_Netflix")
        tile.performScrollTo()
        tile.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()

        // Simulate Android TV held OK: initial down, long-press repeat, trailing repeat, then up.
        val downTime = 1000L
        tile.performKeyPress(KeyEvent(AndroidKeyEvent(downTime, downTime, AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_DPAD_CENTER, 0)))
        tile.performKeyPress(
            KeyEvent(
                AndroidKeyEvent(
                    downTime,
                    downTime + 400L,
                    AndroidKeyEvent.ACTION_DOWN,
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    1,
                    0,
                    -1,
                    0,
                    AndroidKeyEvent.FLAG_LONG_PRESS,
                ),
            ),
        )
        composeRule.waitForIdle()
        assertEquals("Netflix", movingTile)
        assertEquals(null, openedApp)

        // Trailing repeat while still holding OK must not exit arrange mode.
        tile.performKeyPress(KeyEvent(AndroidKeyEvent(downTime, downTime + 460L, AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_DPAD_CENTER, 2)))
        tile.performKeyPress(KeyEvent(AndroidKeyEvent(downTime, downTime + 520L, AndroidKeyEvent.ACTION_UP, AndroidKeyEvent.KEYCODE_DPAD_CENTER, 0)))
        composeRule.waitForIdle()

        assertEquals("Netflix", movingTile)
        assertEquals(0, endMoveCount)
        assertEquals(null, openedApp)

        // A fresh short OK press now drops the tile without launching.
        tile.performKeyPress(KeyEvent(AndroidKeyEvent(2000L, 2000L, AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_DPAD_CENTER, 0)))
        tile.performKeyPress(KeyEvent(AndroidKeyEvent(2000L, 2050L, AndroidKeyEvent.ACTION_UP, AndroidKeyEvent.KEYCODE_DPAD_CENTER, 0)))
        composeRule.waitForIdle()
        assertEquals(null, movingTile)
        assertEquals(1, endMoveCount)
    }
}
