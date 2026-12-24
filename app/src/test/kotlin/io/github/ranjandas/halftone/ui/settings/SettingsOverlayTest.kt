package io.github.ranjandas.halftone.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.ForecastData
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.SunTimes
import io.github.ranjandas.halftone.data.AppAboutInfo
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class SettingsOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `updates themes, patterns, toggles, prefs, previews and displays About Halftone`() {
        var settingsState by mutableStateOf(
            ProfileSettings(hidden = listOf("Plex")),
        )
        var previewPart by mutableStateOf<DayPart?>(null)
        var previewLate by mutableStateOf(false)
        var flashCount by mutableIntStateOf(0)
        var homeSettingsOpened = 0
        var deviceSettingsOpened = 0
        var placePickerOpened = 0
        var calendarLinkOpened = 0
        var closedCount = 0

        val about = AppAboutInfo(
            versionName = "0.1.0",
            versionCode = 1,
            buildDate = "2026-12-08",
            buildTimestamp = "2026-12-08T09:00:00Z",
            gitSha = "abc1234",
            buildType = "Debug",
            isDefaultHomeLauncher = false,
            deviceModel = "Google Chromecast",
            androidVersion = "13",
            apiLevel = 33,
            displayResolution = "1920×1080",
            refreshRateHz = 60,
            rendererKind = WallpaperRendererKind.AGSL_SHADER,
            repoUrl = "https://github.com/Ranjandas/halftone-androidtv",
            guideUrl = "https://ranjandas.github.io/halftone-androidtv/guide.html",
        )
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                SettingsOverlay(
                    store = HalftoneStore(),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    settings = settingsState,
                    aboutInfo = about,
                    previewPart = previewPart,
                    previewLate = previewLate,
                    onUpdateSettings = { transform -> settingsState = transform(settingsState) },
                    onResetProfile = { settingsState = ProfileSettings() },
                    onPreviewPartChange = { previewPart = it },
                    onPreviewLateChange = { previewLate = it },
                    onOpenPlacePicker = { placePickerOpened++ },
                    onOpenCalendarLink = { calendarLinkOpened++ },
                    onOpenHomeSettings = { homeSettingsOpened++ },
                    onOpenDeviceSettings = { deviceSettingsOpened++ },
                    onFlash = { flashCount++ },
                    onToast = {},
                    onClose = { closedCount++ },
                )
            }
        }

        // Theme selection
        composeRule.onNodeWithTag("theme_moss").performScrollTo().performClick()
        assertEquals("moss", settingsState.theme)
        assertTrue(flashCount >= 1)

        // Follows the day card switches theme back to auto without showing the 28-dot matrix
        composeRule.onNodeWithTag("theme_auto").performScrollTo().performClick()
        assertEquals("auto", settingsState.theme)
        composeRule.onNodeWithTag("daypart_dawn_kraft").assertDoesNotExist()

        // Pattern selection
        composeRule.onNodeWithTag("pattern_hatch").performScrollTo().performClick()
        assertEquals("hatch", settingsState.pattern)

        // Home toggle
        composeRule.onNodeWithTag("toggle_weather").performScrollTo().performClick()
        assertFalse(settingsState.show["weather"] == true)

        // Preferences + unhide + Android settings + Weather location + Calendar line
        composeRule.onNodeWithTag("pref_unit_F").performScrollTo().performClick()
        assertEquals("F", settingsState.unit)

        composeRule.onNodeWithTag("pref_motion_eink").performScrollTo().performClick()
        assertEquals("eink", settingsState.motion)

        composeRule.onNodeWithTag("unhide_apps").performScrollTo().performClick()
        assertTrue(settingsState.hidden.isEmpty())

        composeRule.onNodeWithTag("open_android_settings").performScrollTo().performClick()
        assertEquals(1, deviceSettingsOpened)

        composeRule.onNodeWithTag("open_place_picker").performScrollTo().performClick()
        assertEquals(1, placePickerOpened)

        composeRule.onNodeWithTag("open_calendar_link").performScrollTo()
        composeRule.onNodeWithText("Add iCal link").assertExists()
        composeRule.onNodeWithTag("open_calendar_link").performClick()
        assertEquals(1, calendarLinkOpened)

        // Preview controls
        composeRule.onNodeWithTag("prev_part_night").performScrollTo().performClick()
        assertEquals(DayPart.NIGHT, previewPart)
        composeRule.onNodeWithTag("prev_late_true").performScrollTo().performClick()
        assertTrue(previewLate)

        // About Halftone assertions
        composeRule.onNodeWithTag("about_build_card").performScrollTo().assertExists()
        composeRule.onNodeWithText("v0.1.0 (1)").assertExists()
        composeRule.onNodeWithText("2026-12-08").assertExists()
        composeRule.onNodeWithText("abc1234").assertExists()
        composeRule.onNodeWithText("Not set as default").assertExists()
        composeRule.onNodeWithTag("about_qr_code").performScrollTo().assertExists()

        composeRule.onNodeWithTag("open_home_settings").performScrollTo().performClick()
        assertEquals(1, homeSettingsOpened)

        composeRule.onNodeWithTag("settings_header").assertExists()
        composeRule.onNodeWithTag("settings_done").performClick()
        assertEquals(1, closedCount)
    }

    @Test
    fun `follows sunrise and sunset times when sunToday is provided`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val forecast = ForecastData(
            t = 22,
            c = "Clear",
            i = "sun",
            isDay = false,
            hi = 25,
            lo = 14,
            h = 50,
            w = 10,
            d = emptyList(),
        )

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                SettingsOverlay(
                    store = HalftoneStore(calendar = "https://example.com/cal.ics"),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    settings = ProfileSettings(),
                    aboutInfo = AppAboutInfo(
                        versionName = "0.2.0",
                        versionCode = 2,
                        buildDate = "2026-12-08",
                        buildTimestamp = "2026-12-08T09:00:00Z",
                        gitSha = "abc1234",
                        buildType = "Debug",
                        isDefaultHomeLauncher = false,
                        deviceModel = "TV",
                        androidVersion = "13",
                        apiLevel = 33,
                        displayResolution = "1920×1080",
                        refreshRateHz = 60,
                        rendererKind = WallpaperRendererKind.AGSL_SHADER,
                        repoUrl = "https://github.com/Ranjandas/halftone-androidtv",
                        guideUrl = "https://ranjandas.github.io/halftone-androidtv/guide.html",
                    ),
                    sunToday = SunTimes(riseMinutes = 360, setMinutes = 1200),
                    liveForecast = forecast,
                    previewPart = null,
                    previewLate = false,
                    onUpdateSettings = {},
                    onResetProfile = {},
                    onPreviewPartChange = {},
                    onPreviewLateChange = {},
                    onOpenPlacePicker = {},
                    onOpenHomeSettings = {},
                    onOpenDeviceSettings = {},
                    onFlash = {},
                    onToast = {},
                    onClose = {},
                )
            }
        }

        composeRule.onNodeWithTag("daypart_note").assertDoesNotExist()
        composeRule.onNodeWithTag("open_calendar_link").performScrollTo()
        composeRule.onNodeWithText("Linked · Change").assertExists()
    }

    @Test
    fun `manages profiles, kids flag, Kids PIN buttons, and startup Ask toggle`() {
        var storeState by mutableStateOf(HalftoneStore())
        var renamed: String? = null
        var addedCount = 0
        var pinConfigured = 0
        var pinRemoved = 0
        var profileRemoved: String? = null
        var whoOpened = 0
        var addAppsOpened = 0
        var pinnedAppsOpened = 0
        var dreamSettingsOpened = 0
        var startAmbientClicked = 0
        var settingsState by mutableStateOf(ProfileSettings(row = "pinned", pinned = listOf("YouTube")))

        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                SettingsOverlay(
                    store = storeState,
                    profile = storeState.profiles.first { it.id == storeState.cur },
                    settings = settingsState,
                    aboutInfo = AppAboutInfo(
                        versionName = "0.2.0",
                        versionCode = 2,
                        buildDate = "2026-12-08",
                        buildTimestamp = "2026-12-08T09:00:00Z",
                        gitSha = "abc1234",
                        buildType = "Debug",
                        isDefaultHomeLauncher = false,
                        deviceModel = "TV",
                        androidVersion = "13",
                        apiLevel = 33,
                        displayResolution = "1920×1080",
                        refreshRateHz = 60,
                        rendererKind = WallpaperRendererKind.AGSL_SHADER,
                        repoUrl = "https://github.com/Ranjandas/halftone-androidtv",
                        guideUrl = "https://ranjandas.github.io/halftone-androidtv/guide.html",
                    ),
                    previewPart = null,
                    previewLate = false,
                    onUpdateSettings = { transform -> settingsState = transform(settingsState) },
                    onUpdateStore = { transform -> storeState = transform(storeState) },
                    onResetProfile = {},
                    onPreviewPartChange = {},
                    onPreviewLateChange = {},
                    onOpenWho = { whoOpened++ },
                    onOpenPinnedApps = { pinnedAppsOpened++ },
                    onOpenAddApps = { addAppsOpened++ },
                    onOpenDreamSettings = { dreamSettingsOpened++ },
                    onStartAmbient = { startAmbientClicked++ },
                    onRenameProfile = { renamed = it.id },
                    onAddProfile = { addedCount++ },
                    onConfigurePin = { pinConfigured++ },
                    onRemovePin = { pinRemoved++ },
                    onRemoveProfile = { profileRemoved = it.id },
                    onOpenHomeSettings = {},
                    onOpenDeviceSettings = {},
                    onFlash = {},
                    onToast = {},
                    onClose = {},
                )
            }
        }

        // Toggle "Ask who's watching at start"
        composeRule.onNodeWithTag("pref_ask_true").performScrollTo().performClick()
        assertTrue(storeState.ask)

        // OLED care & wind-down preferences + Screensaver + Start Ambient
        composeRule.onNodeWithTag("pref_shift_false").performScrollTo().performClick()
        assertFalse(settingsState.shift)
        composeRule.onNodeWithTag("pref_ambient_15").performScrollTo().performClick()
        assertEquals("15", settingsState.ambient)
        composeRule.onNodeWithTag("pref_wind_false").performScrollTo().performClick()
        assertFalse(settingsState.wind)
        composeRule.onNodeWithTag("pref_quiet_from_20").performScrollTo().performClick()
        assertEquals("20", settingsState.quietFrom)
        composeRule.onNodeWithTag("pref_quiet_to_7").performScrollTo().performClick()
        assertEquals("7", settingsState.quietTo)
        composeRule.onNodeWithTag("pref_break_after_90").performScrollTo().performClick()
        assertEquals("90", settingsState.breakAfter)
        composeRule.onNodeWithTag("open_dream_settings").performScrollTo().performClick()
        assertEquals(1, dreamSettingsOpened)

        // Show all installed apps gates "Add an app": hidden while On, shown once toggled Off
        composeRule.onNodeWithTag("all_apps_auto_hint").performScrollTo().assertExists()
        composeRule.onNodeWithTag("open_add_apps").assertDoesNotExist()
        composeRule.onNodeWithTag("pref_show_all_apps_false").performScrollTo().performClick()
        assertFalse(settingsState.showAllApps)
        composeRule.onNodeWithTag("open_add_apps").performScrollTo().performClick()
        assertEquals(1, addAppsOpened)
        composeRule.onNodeWithTag("open_pinned_apps").performScrollTo()
        composeRule.onNodeWithText("1 pinned · Change").assertExists()
        composeRule.onNodeWithTag("open_pinned_apps").performClick()
        assertEquals(1, pinnedAppsOpened)

        // Profile row actions: Picture cycles avatar, Colour cycles ink, Make Kids toggles flag
        composeRule.onNodeWithTag("prof_avatar_guest").performScrollTo().performClick()
        assertEquals("sun", storeState.profiles.first { it.id == "guest" }.avatar)

        composeRule.onNodeWithTag("prof_ink_guest").performScrollTo().performClick()
        assertEquals(2, storeState.profiles.first { it.id == "guest" }.ink)

        composeRule.onNodeWithTag("prof_kids_guest").performScrollTo().performClick()
        assertTrue(storeState.profiles.first { it.id == "guest" }.kids)

        composeRule.onNodeWithTag("prof_rename_you").performScrollTo().performClick()
        assertEquals("you", renamed)

        // First OK on Remove arms confirmation without deleting (#121)
        composeRule.onNodeWithTag("prof_remove_guest").performScrollTo().requestFocus()
        composeRule.onNodeWithTag("prof_remove_guest").assertIsFocused()
        composeRule.onNodeWithTag("prof_remove_guest").performKeyInput { pressKey(Key.DirectionCenter) }
        assertNull(profileRemoved)
        composeRule.onNodeWithTag("prof_remove_guest").assertTextEquals("Press OK again to remove")

        // Moving focus away cancels the armed confirmation
        composeRule.onNodeWithTag("prof_kids_guest").requestFocus()
        composeRule.waitForIdle()
        assertNull(profileRemoved)
        composeRule.onNodeWithTag("prof_remove_guest").assertTextEquals("Remove")

        // Timeout also cancels while keeping focus on the Remove button
        composeRule.onNodeWithTag("prof_remove_guest").requestFocus()
        composeRule.onNodeWithTag("prof_remove_guest").performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNodeWithTag("prof_remove_guest").assertTextEquals("Press OK again to remove")
        composeRule.mainClock.advanceTimeBy(4100L)
        composeRule.waitForIdle()
        assertNull(profileRemoved)
        composeRule.onNodeWithTag("prof_remove_guest").assertTextEquals("Remove")
        composeRule.onNodeWithTag("prof_remove_guest").assertIsFocused()

        // Second OK while armed confirms profile removal
        composeRule.onNodeWithTag("prof_remove_guest").performKeyInput { pressKey(Key.DirectionCenter) }
        assertNull(profileRemoved)
        composeRule.onNodeWithTag("prof_remove_guest").assertTextEquals("Press OK again to remove")
        composeRule.onNodeWithTag("prof_remove_guest").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals("guest", profileRemoved)
        composeRule.onNodeWithTag("prof_remove_guest").assertTextEquals("Remove")

        composeRule.onNodeWithTag("prof_add").performScrollTo().performClick()
        assertEquals(1, addedCount)

        composeRule.onNodeWithTag("prof_pin").performScrollTo().performClick()
        assertEquals(1, pinConfigured)

        // When PIN is set, Remove PIN button appears and label updates to Change Kids PIN
        composeRule.runOnIdle { storeState = storeState.copy(pin = "1234") }
        composeRule.onNodeWithTag("prof_nopin").performScrollTo().performClick()
        assertEquals(1, pinRemoved)

        composeRule.onNodeWithTag("open_who_from_settings").performScrollTo().performClick()
        assertEquals(1, whoOpened)

        composeRule.onNodeWithTag("start_ambient_now").performScrollTo().performClick()
        assertEquals(1, startAmbientClicked)
    }

    @Test
    fun `backup and restore renders all four pills and arms Load from file for second OK`() {
        var qrOpened = 0
        var saveFile = 0
        var loadFile = 0
        var loadLink = 0
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                SettingsOverlay(
                    store = HalftoneStore(),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    settings = ProfileSettings(),
                    aboutInfo = AppAboutInfo(
                        versionName = "0.3.0",
                        versionCode = 3,
                        buildDate = "2026-12-08",
                        buildTimestamp = "2026-12-08T09:00:00Z",
                        gitSha = "abc1234",
                        buildType = "Debug",
                        isDefaultHomeLauncher = false,
                        deviceModel = "TV",
                        androidVersion = "14",
                        apiLevel = 34,
                        displayResolution = "1920×1080",
                        refreshRateHz = 60,
                        rendererKind = WallpaperRendererKind.AGSL_SHADER,
                        repoUrl = "https://github.com/Ranjandas/halftone-androidtv",
                        guideUrl = "https://ranjandas.github.io/halftone-androidtv/guide.html",
                    ),
                    previewPart = null,
                    previewLate = false,
                    onUpdateSettings = {},
                    onResetProfile = {},
                    onPreviewPartChange = {},
                    onPreviewLateChange = {},
                    onOpenBackupQr = { qrOpened++ },
                    onBackupSaveFile = { saveFile++ },
                    onBackupLoadFile = { loadFile++ },
                    onBackupLoadLink = { loadLink++ },
                    onOpenHomeSettings = {},
                    onOpenDeviceSettings = {},
                    onFlash = {},
                    onToast = {},
                    onClose = {},
                )
            }
        }

        composeRule.onNodeWithTag("backup_qr").performScrollTo().performClick()
        assertEquals(1, qrOpened)

        composeRule.onNodeWithTag("backup_save_file").performScrollTo().performClick()
        assertEquals(1, saveFile)

        // First press arms Load from file without invoking restore callback
        composeRule.onNodeWithTag("backup_load_file").performScrollTo()
        composeRule.onNodeWithText("Load from file").assertExists()
        composeRule.onNodeWithTag("backup_load_file").performClick()
        assertEquals(0, loadFile)
        composeRule.onNodeWithText("Press OK again to replace all settings").assertExists()

        // Second press triggers restore and resets label
        composeRule.onNodeWithTag("backup_load_file").performClick()
        assertEquals(1, loadFile)
        composeRule.onNodeWithText("Load from file").assertExists()

        composeRule.onNodeWithTag("backup_load_link").performScrollTo().performClick()
        assertEquals(1, loadLink)
    }

    @Test
    fun `exposes accessibility headings, selected state, toggle stateDescription, and QR description`() {
        var settingsState by mutableStateOf(ProfileSettings())
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                SettingsOverlay(
                    store = HalftoneStore(),
                    profile = ProfileInfo(id = "you", name = "You", ink = 0),
                    settings = settingsState,
                    aboutInfo = AppAboutInfo(
                        versionName = "0.4.0",
                        versionCode = 4,
                        buildDate = "2026-12-08",
                        buildTimestamp = "2026-12-08T09:00:00Z",
                        gitSha = "abc1234",
                        buildType = "Debug",
                        isDefaultHomeLauncher = true,
                        deviceModel = "Google TV Streamer",
                        androidVersion = "14",
                        apiLevel = 34,
                        displayResolution = "1920×1080",
                        refreshRateHz = 60,
                        rendererKind = WallpaperRendererKind.AGSL_SHADER,
                        repoUrl = "https://github.com/Ranjandas/halftone-androidtv",
                        guideUrl = "https://ranjandas.github.io/halftone-androidtv/guide.html",
                    ),
                    previewPart = null,
                    previewLate = false,
                    onUpdateSettings = { transform -> settingsState = transform(settingsState) },
                    onResetProfile = {},
                    onPreviewPartChange = {},
                    onPreviewLateChange = {},
                    onOpenHomeSettings = {},
                    onOpenDeviceSettings = {},
                    onFlash = {},
                    onToast = {},
                    onClose = {},
                )
            }
        }

        val headingMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        composeRule.onNodeWithText("Theme").assert(headingMatcher)
        composeRule.onNodeWithTag("theme_auto").assert(isSelected())

        composeRule.onNodeWithText("Back up and restore").performScrollTo().assert(headingMatcher)
        composeRule.onNodeWithText("About Halftone").performScrollTo().assert(headingMatcher)
        composeRule.onNodeWithTag("about_qr_code")
            .performScrollTo()
            .assertContentDescriptionEquals("QR code for Halftone User Guide")

        composeRule.onNodeWithTag("toggle_weather")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "On"))
            .performClick()
        composeRule.onNodeWithTag("toggle_weather")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off"))
    }

    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    @Test
    fun `SettingsBringIntoViewSpec keeps focused controls inside viewport with margin`() {
        val viewport = 800f
        // Item comfortably inside viewport -> no jump
        assertEquals(0f, SettingsBringIntoViewSpec.calculateScrollDistance(200f, 80f, viewport), 0.1f)
        // Item partially clipped at top edge -> scrolls up so item lands around 28% from top
        val topClipScroll = SettingsBringIntoViewSpec.calculateScrollDistance(-20f, 80f, viewport)
        assertTrue("Expected negative scroll to pull clipped item down, got $topClipScroll", topClipScroll < -100f)
        // Item below bottom margin -> scrolls down so item lands around 28% from top
        val bottomClipScroll = SettingsBringIntoViewSpec.calculateScrollDistance(740f, 80f, viewport)
        assertTrue("Expected positive scroll to bring lower item into pivot, got $bottomClipScroll", bottomClipScroll > 400f)
    }

    @Test
    fun `Right on First row Hidden keeps focus and scroll unchanged instead of jumping to Remove`() {
        val scrollState = androidx.compose.foundation.ScrollState(0)
        val store = HalftoneStore(
            cur = "you",
            profiles = listOf(
                ProfileInfo(id = "you", name = "You", ink = 0, avatar = "star"),
                ProfileInfo(id = "guest", name = "Guest", ink = 1, avatar = "moon"),
            ),
        )
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                SettingsOverlay(
                    store = store,
                    profile = store.profiles.first(),
                    settings = ProfileSettings(),
                    aboutInfo = AppAboutInfo(
                        versionName = "0.6.1",
                        versionCode = 61,
                        buildDate = "2026-12-24",
                        buildTimestamp = "2026-12-24T00:00:00Z",
                        gitSha = "abc1234",
                        buildType = "Debug",
                        isDefaultHomeLauncher = false,
                        deviceModel = "TV",
                        androidVersion = "14",
                        apiLevel = 34,
                        displayResolution = "1920×1080",
                        refreshRateHz = 60,
                        rendererKind = WallpaperRendererKind.AGSL_SHADER,
                        repoUrl = "https://github.com/Ranjandas/halftone-androidtv",
                        guideUrl = "https://ranjandas.github.io/halftone-androidtv/guide.html",
                    ),
                    previewPart = null,
                    previewLate = false,
                    onUpdateSettings = {},
                    onResetProfile = {},
                    onPreviewPartChange = {},
                    onPreviewLateChange = {},
                    onOpenHomeSettings = {},
                    onOpenDeviceSettings = {},
                    onFlash = {},
                    onToast = {},
                    onClose = {},
                    scrollState = scrollState,
                )
            }
        }

        // Move to First row -> Hidden (last option in right-column row) and press Right
        composeRule.onNodeWithTag("pref_row_off").performScrollTo().requestFocus()
        composeRule.waitForIdle()
        val scrollBefore = scrollState.value
        composeRule.onNodeWithTag("pref_row_off").assertIsFocused()

        composeRule.onNodeWithTag("pref_row_off").performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pref_row_off").assertIsFocused()
        assertEquals("Scroll position should not change on cancelled Right", scrollBefore, scrollState.value)

        // Left-column first option ("No" / pref_ask_false) cancels Left
        composeRule.onNodeWithTag("pref_ask_false").performScrollTo().requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pref_ask_false").performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pref_ask_false").assertIsFocused()

        // Left-column last option ("Yes" / pref_ask_true) still moves Right into the right-column row
        composeRule.onNodeWithTag("pref_ask_true").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pref_ask_true").performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pref_row_recent").assertIsFocused()
    }
}
