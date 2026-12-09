package io.github.ranjandas.halftone.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

class HalftoneCoreTest {

    @Test
    fun `themes expose exact hexes and derived palette values`() {
        assertEquals(8, HalftoneThemes.ALL.size)
        assertEquals(7, HalftoneThemes.DAY_PART_THEMES.size)
        assertTrue(HalftoneThemes.EINK in HalftoneThemes.DAY_PART_THEMES)
        assertFalse(HalftoneThemes.CHRISTMAS in HalftoneThemes.DAY_PART_THEMES)
        assertTrue(HalftoneThemes.CHRISTMAS.isSeasonal)
        assertFalse(HalftoneThemes.EINK.isSeasonal)
        assertEquals(MotionMode.CALM, HalftoneThemes.resolveEffectiveMotionMode(HalftoneThemes.CHRISTMAS.id, MotionMode.EINK))
        assertEquals(MotionMode.STILL, HalftoneThemes.resolveEffectiveMotionMode(HalftoneThemes.CHRISTMAS.id, MotionMode.STILL))
        assertEquals(MotionMode.EINK, HalftoneThemes.resolveEffectiveMotionMode(HalftoneThemes.EINK.id, MotionMode.EINK))

        val newsprint = HalftoneThemes.NEWSPRINT.derivePalette()
        assertFalse(newsprint.isDark)
        assertEquals(0xFFEFE9DC.toInt(), newsprint.paper)
        assertEquals(0xFF1F1D1A.toInt(), newsprint.ink)
        assertEquals(0xFFC8604E.toInt(), newsprint.accent)
        assertEquals(0.80f, newsprint.blobOpacity, 0.001f)
        assertEquals(0.55f, newsprint.fibreOpacity, 0.001f)

        val night = HalftoneThemes.NIGHT_PAPER.derivePalette()
        assertTrue(night.isDark)
        assertEquals(0.55f, night.blobOpacity, 0.001f)
        assertEquals(0.25f, night.fibreOpacity, 0.001f)

        // colorMix with transparent behaves like CSS color-mix(in srgb, paper 82%, transparent)
        assertEquals(withAlpha(newsprint.paper, 0.82f), colorMix(newsprint.paper, 0, 0.82f))
    }

    @Test
    fun `weather pattern follows live conditions, with night variants`() {
        fun look(icon: String, isDay: Boolean) =
            PatternResolver.resolvePattern(WallpaperPattern.WEATHER, icon, 0f, isDay)

        assertEquals(ResolvedPattern(WallpaperPattern.DOTS, 15f, FallMotion.NONE), look("sun", true))
        assertEquals(ResolvedPattern(WallpaperPattern.HATCH, 45f, FallMotion.NONE), look("pc", true))
        assertEquals(ResolvedPattern(WallpaperPattern.STIPPLE, 0f, FallMotion.NONE), look("fog", true))
        assertEquals(ResolvedPattern(WallpaperPattern.LINES, 72f, FallMotion.RAIN), look("rain", true))
        assertEquals(ResolvedPattern(WallpaperPattern.LINES, 60f, FallMotion.STORM), look("storm", true))
        assertEquals(ResolvedPattern(WallpaperPattern.DITHER, 0f, FallMotion.SNOW), look("snow", true))
        assertEquals(ResolvedPattern(WallpaperPattern.RIPPLE, 0f, FallMotion.NONE), look("sun", false))
        assertEquals(ResolvedPattern(WallpaperPattern.HATCH, 0f, FallMotion.NONE), look("pc", false))
        assertEquals(ResolvedPattern(WallpaperPattern.LINES, 72f, FallMotion.RAIN), look("rain", false))
        assertEquals(
            ResolvedPattern(WallpaperPattern.DOTS, 15f, FallMotion.NONE),
            PatternResolver.resolvePattern(WallpaperPattern.DOTS, "rain", 15f, false),
        )
    }

    @Test
    fun `sun times come from matching forecast day`() {
        val days = listOf("2026-12-07", "2026-12-08")
        val sunrise = listOf("2026-12-07T05:55", "2026-12-08T05:56")
        val sunset = listOf("2026-12-07T20:41", "2026-12-08T20:42")
        assertEquals(SunTimes(356, 1242), DayPartCalculator.sunTimes(days, sunrise, sunset, "2026-12-08"))
        assertNull(DayPartCalculator.sunTimes(days, sunrise, sunset, "2026-12-09"))
        assertNull(DayPartCalculator.sunTimes(emptyList(), emptyList(), emptyList(), "2026-12-07"))
    }

    @Test
    fun `parts of the day follow sunrise and sunset`() {
        val melbourne = SunTimes(5 * 60 + 55, 20 * 60 + 41)
        assertEquals(DayPartBounds(310, 475, 1151, 1271), DayPartCalculator.dayPartBounds(melbourne))
        assertEquals(DayPart.NIGHT, DayPartCalculator.dayPartAt(5 * 60, melbourne))
        assertEquals(DayPart.DAWN, DayPartCalculator.dayPartAt(5 * 60 + 10, melbourne))
        assertEquals(DayPart.DAY, DayPartCalculator.dayPartAt(12 * 60, melbourne))
        assertEquals(DayPart.DAY, DayPartCalculator.dayPartAt(17 * 60, melbourne))
        assertEquals(DayPart.GOLDEN, DayPartCalculator.dayPartAt(19 * 60 + 30, melbourne))
        assertEquals(DayPart.NIGHT, DayPartCalculator.dayPartAt(21 * 60 + 30, melbourne))

        val london = SunTimes(8 * 60, 15 * 60 + 50)
        assertEquals(DayPart.DAWN, DayPartCalculator.dayPartAt(9 * 60, london))
        assertEquals(DayPart.GOLDEN, DayPartCalculator.dayPartAt(15 * 60, london))
        assertEquals(DayPart.NIGHT, DayPartCalculator.dayPartAt(17 * 60, london))
    }

    @Test
    fun `without sun times the parts fall back to fixed hours`() {
        assertEquals(DayPart.DAWN, DayPartCalculator.dayPartAt(6 * 60, null))
        assertEquals(DayPart.GOLDEN, DayPartCalculator.dayPartAt(17 * 60, null))
        assertEquals(DayPart.NIGHT, DayPartCalculator.dayPart(0))
        assertEquals(DayPart.DAWN, DayPartCalculator.dayPart(5))
        assertEquals(DayPart.DAY, DayPartCalculator.dayPart(9))
        assertEquals(DayPart.GOLDEN, DayPartCalculator.dayPart(16))
        assertEquals(DayPart.NIGHT, DayPartCalculator.dayPart(19))
    }

    @Test
    fun `each part can use its own theme and preview lands inside it`() {
        val sun = SunTimes(355, 1241)
        val themes = mapOf("dawn" to "riso", "day" to "moss", "golden" to "kraft", "night" to "newsprint")
        assertEquals("moss", DayPartCalculator.resolveThemeId("auto", 12, 0, sun, themes))
        assertEquals("newsprint", DayPartCalculator.resolveThemeId("auto", 23, 0, sun, themes))
        assertEquals("kraft", DayPartCalculator.resolveThemeId("auto", 19, 30, sun, null))
        assertEquals("kraft", DayPartCalculator.resolveThemeId("kraft", 3, 0, sun, themes))

        for (part in DayPart.entries) {
            assertEquals(part, DayPartCalculator.dayPartAt(DayPartCalculator.dayPartMiddle(part, sun), sun))
            assertEquals(part, DayPartCalculator.dayPartAt(DayPartCalculator.dayPartMiddle(part, null), null))
        }
    }

    @Test
    fun `greeting, clockParts, duration, temperature, wind, dayOfYear and words`() {
        assertEquals("Good night", ClockAndEdition.greeting(3))
        assertEquals("Good morning", ClockAndEdition.greeting(7))
        assertEquals("Good afternoon", ClockAndEdition.greeting(13))
        assertEquals("Good evening", ClockAndEdition.greeting(19))
        assertEquals("Good night", ClockAndEdition.greeting(22))

        assertEquals("0:00:00", ClockAndEdition.formatDuration(-5.0))
        assertEquals("1:01:01", ClockAndEdition.formatDuration(3661L))
        assertEquals("2:15:00", ClockAndEdition.formatDuration(8100.9))

        assertEquals(ClockParts("12", "05", "AM"), ClockAndEdition.clockParts(0, 5, false))
        assertEquals(ClockParts("00", "05", ""), ClockAndEdition.clockParts(0, 5, true))
        assertEquals(ClockParts("7", "41", "PM"), ClockAndEdition.clockParts(19, 41, false))
        assertEquals("8:41 pm", ClockAndEdition.formatLocalTime("2026-12-07T20:41", false))
        assertEquals("05:05", ClockAndEdition.formatLocalTime("2026-12-07T05:05", true))

        assertEquals("22°", ClockAndEdition.temperature(22.0, "C"))
        assertEquals("72°", ClockAndEdition.temperature(22.0, "F"))
        assertEquals("-40°", ClockAndEdition.temperature(-40.0, "F"))
        assertEquals("14 km/h", ClockAndEdition.windSpeed(14.0, "C"))
        assertEquals("9 mph", ClockAndEdition.windSpeed(14.0, "F"))

        assertEquals(1, ClockAndEdition.dayOfYear(LocalDate.of(2026, 1, 1)))
        assertEquals(365, ClockAndEdition.dayOfYear(LocalDate.of(2026, 12, 31)))
        assertEquals(159, Words.ALL.size)
        assertEquals("petrichor", ClockAndEdition.wordOfTheDay(1).word)
    }

    @Test
    fun `wind down, session start, pixel shift and ambient nudge`() {
        assertFalse(SettingsLogic.isLongSession(7199, true))
        assertTrue(SettingsLogic.isLongSession(7200, true))
        assertFalse(SettingsLogic.isLongSession(9000, false))
        assertFalse(SettingsLogic.isLongSession(99999, true, 0))

        assertTrue(SettingsLogic.isQuietHour(22, true))
        assertTrue(SettingsLogic.isQuietHour(4, true))
        assertFalse(SettingsLogic.isQuietHour(5, true))
        assertFalse(SettingsLogic.isQuietHour(23, false))
        assertFalse(SettingsLogic.isQuietHour(3, true, 5, 5))

        val start = 1000L
        assertEquals(start, SettingsLogic.sessionStart(start, 5000L, 6000L))
        assertEquals(5000L + 11 * 60_000L, SettingsLogic.sessionStart(start, 5000L, 5000L + 11 * 60_000L))

        val pts = (0 until 10).map { SettingsLogic.pixelShift(it) }
        assertEquals(0 to 0, pts[0])
        assertEquals(pts[0], pts[9])
        assertEquals(9, pts.take(9).toSet().size)
        for (i in 1 until pts.size) {
            assertTrue(abs(pts[i].first - pts[i - 1].first) <= 4)
            assertTrue(abs(pts[i].second - pts[i - 1].second) <= 4)
        }

        assertEquals(-130 to -100, SettingsLogic.ambientNudge({ 0.0 }))
        assertEquals(130 to 100, SettingsLogic.ambientNudge({ 1.0 }))
        assertEquals(0 to 0, SettingsLogic.ambientNudge({ 0.5 }))
    }

    @Test
    fun `mergeSettings, settingsDiff, moveTile and backup round-trip`() {
        val defaults = SettingsLogic.defaultProfileSettings(isKids = false, defaultOrder = listOf("A", "B", "C"))
        val patch = ProfileSettingsPatch(
            theme = "sonoma",
            pattern = "gone",
            motion = "lively",
            order = listOf("B", "Removed"),
            hidden = listOf("Removed", "A"),
            show = mapOf("weather" to false, "continue" to false),
        )
        val merged = SettingsLogic.mergeSettings(
            defaults,
            patch,
            knownThemes = setOf("moss"),
            knownPatterns = setOf("dots", "lines"),
            knownBuiltInApps = listOf("A", "B", "C"),
        )
        assertEquals("auto", merged.theme)
        assertEquals("dots", merged.pattern)
        assertEquals("calm", merged.motion)
        assertEquals(listOf("B", "A", "C"), merged.order)
        assertEquals(listOf("A"), merged.hidden)
        assertEquals(false, merged.show["weather"])
        assertEquals("off", merged.row)
        assertFalse("continue" in merged.show)

        val diff = SettingsLogic.settingsDiff(defaults, defaults.copy(unit = "F", order = listOf("B", "A", "C")))
        assertEquals("F", diff.unit)
        assertEquals(listOf("B", "A", "C"), diff.order)
        assertNull(diff.theme)

        assertEquals(listOf("B", "A", "C"), SettingsLogic.moveTile(listOf("A", "B", "C"), emptyList(), "B", 'l'))
        assertEquals(listOf("C", "H", "A"), SettingsLogic.moveTile(listOf("A", "H", "C"), listOf("H"), "C", 'l'))

        val store = HalftoneStore(
            cur = "kids",
            ask = true,
            pin = "1234",
            place = Place("Hobart", -42.88, 147.33),
            data = mapOf("kids" to ProfileSettingsPatch(theme = "moss")),
        )
        val exported = SettingsLogic.exportSettings(store, "2026-12-07T00:00:00.000Z")
        val imported = SettingsLogic.importSettings(exported)
        assertEquals(store, imported)
    }

    @Test
    fun `profiles and PIN helpers enforce kids safety`() {
        val list = defaultProfiles()
        val you = list[0]
        val kids = list[2]
        assertTrue(SettingsLogic.needsPin(kids, you, "1234"))
        assertTrue(SettingsLogic.needsPin(kids, null, "1234"))
        assertFalse(SettingsLogic.needsPin(kids, kids, "1234"))
        assertFalse(SettingsLogic.needsPin(you, kids, "1234"))
        assertFalse(SettingsLogic.needsPin(kids, you, null))
        assertFalse(SettingsLogic.needsPin(kids, you, "12a4"))

        assertEquals("Big Sam", SettingsLogic.cleanName("  Big   Sam  "))
        assertEquals("A very long name", SettingsLogic.cleanName("A very long name indeed"))
        assertFalse(SettingsLogic.canRemoveProfile(list, "you", "you"))
        assertTrue(SettingsLogic.canRemoveProfile(list, "guest", "you"))
        val two = list.filter { it.id != "guest" }
        assertFalse(SettingsLogic.canRemoveProfile(two, "you", "kids"))
        assertFalse(SettingsLogic.canToggleKids(two, "you"))
        assertTrue(SettingsLogic.canToggleKids(two, "kids"))
    }

    @Test
    fun `starter app matching, backfill and iconDarkness`() {
        val installed = listOf(
            InstalledAppInfo("com.netflix.ninja", "Netflix"),
            InstalledAppInfo("com.google.android.youtube.tv", "YouTube"),
            InstalledAppInfo("com.disney.disneyplus", "Disney Plus"),
            InstalledAppInfo("com.amazon.amazonvideo.livingroom", "Amazon Prime Video"),
            InstalledAppInfo("org.xbmc.kodi", "Kodi"),
        )
        assertEquals("com.netflix.ninja", IconHalftone.findInstalledApp("Netflix", installed))
        assertEquals("com.disney.disneyplus", IconHalftone.findInstalledApp("Disney+", installed))
        assertEquals("com.amazon.amazonvideo.livingroom", IconHalftone.findInstalledApp("Prime Video", installed))

        val matchedFour = IconHalftone.buildInitialAppOrder(installed)
        assertEquals(listOf("YouTube", "Netflix", "Prime Video", "Disney+"), matchedFour.order)
        assertTrue(matchedFour.added.isEmpty())

        val sparse = listOf(
            InstalledAppInfo("com.google.android.youtube.tv", "YouTube"),
            InstalledAppInfo("org.xbmc.kodi", "Kodi"),
            InstalledAppInfo("org.videolan.vlc", "VLC for Android"),
        )
        val backfilled = IconHalftone.buildInitialAppOrder(sparse)
        assertEquals(listOf("YouTube", "Kodi", "VLC for Android"), backfilled.order)
        assertEquals(2, backfilled.added.size)

        assertEquals("S", IconHalftone.appInitials("Stan"))
        assertEquals("Ai", IconHalftone.appInitials("ABC iview"))
        assertEquals("1p", IconHalftone.appInitials("10 play"))
        assertEquals("?", IconHalftone.appInitials(""))

        // 8x8 icon, 4x4 cells; dark mark in top-left cell on white plate
        val px = ByteArray(8 * 8 * 4)
        for (i in 0 until 64) {
            px[i * 4] = 255.toByte()
            px[i * 4 + 1] = 255.toByte()
            px[i * 4 + 2] = 255.toByte()
            px[i * 4 + 3] = 255.toByte()
        }
        for (y in 1 until 4) {
            for (x in 1 until 4) {
                val i = (y * 8 + x) * 4
                px[i] = 0
                px[i + 1] = 0
                px[i + 2] = 0
                px[i + 3] = 255.toByte()
            }
        }
        val darkness = IconHalftone.iconDarkness(px, 8, 4).map { (it * 100f).roundToInt() / 100f }.toFloatArray()
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 0f), darkness, 0.01f)
    }

    @Test
    fun `recent and pinned rows filter hidden tiles and format agoText`() {
        val s = ProfileSettings(
            order = listOf("A", "B", "C"),
            hidden = listOf("C"),
            recent = listOf(RecentEntry("C", 3L), RecentEntry("B", 2L)),
            pinned = listOf("A", "C"),
            row = "recent",
        )
        assertEquals(listOf(RecentEntry("B", 2L)), SettingsLogic.rowApps(s))
        assertEquals(listOf(RecentEntry("A", 0L)), SettingsLogic.rowApps(s.copy(row = "pinned")))
        assertEquals(emptyList<RecentEntry>(), SettingsLogic.rowApps(s.copy(row = "off")))

        val now = 1_796_644_800_000L
        assertEquals("Just now", SettingsLogic.agoText(now - 20_000L, now))
        assertEquals("12 min ago", SettingsLogic.agoText(now - 12 * 60_000L, now))
        assertEquals("3 h ago", SettingsLogic.agoText(now - 3 * 3_600_000L, now))
        assertEquals("Yesterday", SettingsLogic.agoText(now - 26 * 3_600_000L, now))
        assertEquals("4 days ago", SettingsLogic.agoText(now - 4 * 86_400_000L, now))
        assertNotNull(SettingsLogic.scrollOffset(500f, 600f, 0f, 450f))
    }

    @Test
    fun `addableApps filters out already placed packages and normalized names including hidden tiles`() {
        val catalog = listOf(
            InstalledAppInfo("com.google.android.youtube.tv", "YouTube"),
            InstalledAppInfo("com.netflix.ninja", "Netflix"),
            InstalledAppInfo("com.disney.disneyplus", "Disney Plus"),
            InstalledAppInfo("org.xbmc.kodi", "Kodi"),
            InstalledAppInfo("org.videolan.vlc", "VLC"),
        )
        val onRow = listOf("YouTube", "Netflix", "Disney+")
        val addable = IconHalftone.addableApps(catalog, onRow) { name ->
            when (name) {
                "YouTube" -> "com.google.android.youtube.tv"
                "Netflix" -> "com.netflix.ninja"
                else -> null
            }
        }
        assertEquals(listOf("Kodi", "VLC"), addable.map { it.label })
    }

    @Test
    fun `exportSettings emits backup envelope defaults and importSettings validates backups`() {
        val raw = SettingsLogic.exportSettings(HalftoneStore(), "2026-12-08T00:00:00Z")
        val root = Json.parseToJsonElement(raw).jsonObject
        assertEquals(BACKUP_KIND, root["kind"]?.jsonPrimitive?.contentOrNull)
        assertEquals(SETTINGS_VERSION, root["version"]?.jsonPrimitive?.intOrNull)
        assertEquals("2026-12-08T00:00:00Z", root["exported"]?.jsonPrimitive?.contentOrNull)
        val settingsObj = root["settings"]?.jsonObject
        assertNotNull(settingsObj)
        assertEquals(SETTINGS_VERSION, settingsObj?.get("v")?.jsonPrimitive?.intOrNull)
        assertEquals("you", settingsObj?.get("cur")?.jsonPrimitive?.contentOrNull)
        assertNotNull(settingsObj?.get("profiles"))

        // Valid backup JSON containing extra unknown fields is imported cleanly
        val backupJson = """
            {
              "kind": "halftone-settings",
              "version": 6,
              "exported": "2026-12-08T00:00:00.000Z",
              "settings": {
                "v": 6,
                "cur": "guest",
                "ask": true,
                "profiles": [
                  { "id": "you", "name": "You", "ink": 0, "kids": false, "avatar": "letter" },
                  { "id": "guest", "name": "Guest", "ink": 1, "kids": false, "avatar": "sun" }
                ],
                "pin": "2468",
                "place": { "name": "London", "lat": 51.51, "lon": -0.13 },
                "calendar": "https://example.com/team.ics",
                "extraField": true,
                "data": {
                  "guest": { "theme": "moss", "unknownOption": "ignored" }
                }
              }
            }
        """.trimIndent()
        val imported = SettingsLogic.importSettings(backupJson)
        assertEquals("guest", imported.cur)
        assertTrue(imported.ask)
        assertEquals("2468", imported.pin)
        assertEquals("London", imported.place?.name)
        assertEquals("https://example.com/team.ics", imported.calendar)
        assertEquals("moss", imported.data["guest"]?.theme)

        val invalidCases = listOf(
            "not json",
            """{"version": 6, "settings": {}}""",
            """{"kind": "other", "version": 6, "settings": {}}""",
            """{"kind": "halftone-settings", "version": 6}""",
        )
        invalidCases.forEach { bad ->
            val ex = assertThrows(IllegalArgumentException::class.java) {
                SettingsLogic.importSettings(bad)
            }
            assertEquals("That file isn't a Halftone backup.", ex.message)
        }

        val newerEx = assertThrows(IllegalArgumentException::class.java) {
            SettingsLogic.importSettings("""{"kind":"halftone-settings","version":99,"settings":{"v":99}}""")
        }
        assertEquals("That backup is from a newer Halftone. Update this TV first.", newerEx.message)
    }

    @Test
    fun `showAllApps defaults on for standard profiles, off for Kids, and includes newly installed apps`() {
        val standardDefaults = SettingsLogic.defaultProfileSettings(
            isKids = false,
            defaultOrder = listOf("YouTube", "Netflix"),
        )
        val kidsDefaults = SettingsLogic.defaultProfileSettings(
            isKids = true,
            defaultOrder = listOf("YouTube", "Netflix"),
        )
        assertTrue(standardDefaults.showAllApps)
        assertFalse(kidsDefaults.showAllApps)

        val installedNow = listOf("YouTube", "Netflix", "Jellyfin", "SmartTube")

        // Standard profile (showAllApps = true) automatically includes newly installed apps & preserves order
        val mergedStandard = SettingsLogic.mergeSettings(
            defaults = standardDefaults,
            patch = ProfileSettingsPatch(order = listOf("Netflix", "YouTube"), hidden = listOf("SmartTube")),
            knownBuiltInApps = listOf("YouTube", "Netflix"),
            allInstalledApps = installedNow,
        )
        assertEquals(listOf("Netflix", "YouTube", "Jellyfin", "SmartTube"), mergedStandard.order)
        assertEquals(listOf("SmartTube"), mergedStandard.hidden)

        // Kids profile (showAllApps = false) stays curated and excludes un-added installed apps
        val mergedKids = SettingsLogic.mergeSettings(
            defaults = kidsDefaults,
            patch = null,
            knownBuiltInApps = listOf("YouTube", "Netflix"),
            allInstalledApps = installedNow,
        )
        assertEquals(listOf("YouTube", "Netflix"), mergedKids.order)

        // Toggling showAllApps off on a standard profile persists via settingsDiff
        val diff = SettingsLogic.settingsDiff(standardDefaults, standardDefaults.copy(showAllApps = false))
        assertEquals(false, diff.showAllApps)
    }
}
