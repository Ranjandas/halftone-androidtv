package io.github.ranjandas.halftone.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class HomeSection(val key: String, val label: String) {
    EDITION("edition", "Morning edition"),
    GREETING("greeting", "Greeting"),
    CLOCK("clock", "Clock"),
    DATE("date", "Date"),
    SESSION("session", "Session timer"),
    WEATHER("weather", "Weather"),
    FORECAST("forecast", "5-day forecast"),
    APPS("apps", "Apps"),
    INPUTS("inputs", "Inputs"),
    HINTS("hints", "Remote hints");

    companion object {
        fun byKey(key: String): HomeSection? = entries.firstOrNull { it.key == key }
        fun defaultVisibility(): Map<String, Boolean> = entries.associate { it.key to true }
    }
}

enum class RowMode(val id: String, val label: String) {
    RECENT("recent", "Recent apps"),
    PINNED("pinned", "Pinned apps"),
    OFF("off", "Hidden");

    companion object {
        fun byId(id: String): RowMode = entries.firstOrNull { it.id == id } ?: RECENT
    }
}

enum class IconStyle(val id: String, val label: String) {
    PRINTED("printed", "Printed"),
    LETTER("letter", "Letters"),
    ORIGINAL("original", "Original");

    companion object {
        fun byId(id: String): IconStyle = entries.firstOrNull { it.id == id } ?: PRINTED
    }
}

@Serializable
data class Place(
    val name: String,
    val lat: Double,
    val lon: Double,
)

@Serializable
data class AddedApp(
    val id: String,
    val name: String,
)

@Serializable
data class RecentEntry(
    val name: String,
    val t: Long,
)

@Serializable
data class ProfileInfo(
    val id: String,
    val name: String,
    val ink: Int = 0,
    val kids: Boolean = false,
    val avatar: String = "letter",
)

@Serializable
data class ProfileSettings(
    val theme: String = "auto",
    val motion: String = "calm",
    val pattern: String = "dots",
    val psize: String = "fine",
    val h24: Boolean = false,
    val unit: String = "C",
    val dayThemes: Map<String, String> = DayPart.DEFAULT_THEMES,
    val ambient: String = "5",
    val shift: Boolean = true,
    val wind: Boolean = true,
    val quietFrom: String = "22",
    val quietTo: String = "5",
    val breakAfter: String = "120",
    val order: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
    val added: List<AddedApp> = emptyList(),
    val icons: String = "printed",
    val row: String = "recent",
    val pinned: List<String> = emptyList(),
    val recent: List<RecentEntry> = emptyList(),
    val show: Map<String, Boolean> = HomeSection.defaultVisibility(),
    val backStartsAmbient: Boolean = false,
    val showAllApps: Boolean = true,
)

/**
 * Partial per-profile settings persisted as a diff from defaults so updated defaults
 * reach users who haven't explicitly overridden those fields.
 */
@Serializable
data class ProfileSettingsPatch(
    val theme: String? = null,
    val motion: String? = null,
    val pattern: String? = null,
    val psize: String? = null,
    val h24: Boolean? = null,
    val unit: String? = null,
    val dayThemes: Map<String, String>? = null,
    val ambient: String? = null,
    val shift: Boolean? = null,
    val wind: Boolean? = null,
    val quietFrom: String? = null,
    val quietTo: String? = null,
    val breakAfter: String? = null,
    val order: List<String>? = null,
    val hidden: List<String>? = null,
    val added: List<AddedApp>? = null,
    val icons: String? = null,
    val row: String? = null,
    val pinned: List<String>? = null,
    val recent: List<RecentEntry>? = null,
    val show: Map<String, Boolean>? = null,
    val backStartsAmbient: Boolean? = null,
    val showAllApps: Boolean? = null,
)

@Serializable
data class HalftoneStore(
    val v: Int = SETTINGS_VERSION,
    val cur: String = "you",
    val ask: Boolean = false,
    val profiles: List<ProfileInfo> = defaultProfiles(),
    val pin: String? = null,
    val place: Place? = null,
    val calendar: String? = null,
    val seasonalForAll: Boolean = false,
    val data: Map<String, ProfileSettingsPatch> = emptyMap(),
)

@Serializable
data class HalftoneBackupFile(
    val kind: String = "",
    val version: Int = 0,
    val exported: String = "",
    val settings: HalftoneStore,
)

const val SETTINGS_VERSION = 6
const val BACKUP_KIND = "halftone-settings"
const val BACKUP_FILE = "halftone-settings.json"
const val MAX_PROFILES = 6
const val MAX_RECENT = 8

val AVATARS: List<String> = listOf("letter", "sun", "star", "music", "film", "globe", "grid", "cloud")

fun defaultProfiles(): List<ProfileInfo> = listOf(
    ProfileInfo(id = "you", name = "You", ink = 0),
    ProfileInfo(id = "guest", name = "Guest", ink = 1),
    ProfileInfo(id = "kids", name = "Kids", ink = 2, kids = true),
)

object SettingsLogic {
    val DEFAULT_PLACE = Place(name = "Melbourne", lat = -37.81, lon = 144.96)

    val SAMPLE_PLACES: Map<String, Place> = mapOf(
        "Melbourne" to DEFAULT_PLACE,
        "London" to Place("London", 51.51, -0.13),
        "Bengaluru" to Place("Bengaluru", 12.97, 77.59),
        "San Francisco" to Place("San Francisco", 37.77, -122.42),
    )

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
        prettyPrint = true
    }

    private val backupExportJson: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = true
    }

    fun defaultProfileSettings(
        isKids: Boolean,
        defaultOrder: List<String> = IconHalftone.STARTER_NAMES,
        defaultAdded: List<AddedApp> = emptyList(),
    ): ProfileSettings {
        val base = ProfileSettings(
            order = defaultOrder,
            added = defaultAdded,
        )
        if (!isKids) return base
        val kidsHidden = listOf("Browser", "Plex", "Live TV").filter { it in defaultOrder }
        return base.copy(
            theme = "riso",
            pattern = "ripple",
            hidden = kidsHidden,
            show = base.show + mapOf(
                HomeSection.WEATHER.key to false,
                HomeSection.INPUTS.key to false,
                HomeSection.EDITION.key to false,
            ),
            showAllApps = false,
        )
    }

    /**
     * Merge saved [patch] over [defaults] and repair stale or unknown values.
     */
    fun mergeSettings(
        defaults: ProfileSettings,
        patch: ProfileSettingsPatch?,
        knownThemes: Set<String> = HalftoneThemes.BY_ID.keys,
        knownPatterns: Set<String> = WallpaperPattern.ALL_IDS.toSet(),
        knownBuiltInApps: List<String> = defaults.order,
        allInstalledApps: List<String> = emptyList(),
    ): ProfileSettings {
        val p = patch ?: ProfileSettingsPatch()
        val theme = p.theme?.takeIf { it == "auto" || it in knownThemes } ?: defaults.theme
        val pattern = p.pattern?.takeIf { it in knownPatterns } ?: defaults.pattern
        val dayThemes = defaults.dayThemes.toMutableMap().apply {
            p.dayThemes?.forEach { (part, tId) ->
                if (containsKey(part) && tId in knownThemes) put(part, tId)
            }
        }
        val motion = p.motion?.takeIf { it in MotionMode.ALL_IDS } ?: defaults.motion
        val psize = p.psize?.takeIf { it == "fine" || it == "coarse" } ?: defaults.psize
        val unit = p.unit?.takeIf { it == "C" || it == "F" } ?: defaults.unit
        val icons = p.icons?.takeIf { it in IconStyle.entries.map { e -> e.id } } ?: defaults.icons
        val showAllApps = p.showAllApps ?: defaults.showAllApps

        val added = cleanAdded(p.added ?: defaults.added, knownBuiltInApps)
        val allApps = if (showAllApps && allInstalledApps.isNotEmpty()) {
            val installedSet = allInstalledApps.toSet()
            (knownBuiltInApps.filter { it in installedSet } + allInstalledApps).distinct()
        } else {
            knownBuiltInApps + added.map { it.name }.filter { it !in knownBuiltInApps }
        }
        val savedOrder = p.order ?: defaults.order
        val order = savedOrder.filter { it in allApps } + allApps.filter { it !in savedOrder }
        val hidden = (p.hidden ?: defaults.hidden).filter { it in allApps }.distinct()

        val rawShow = defaults.show.toMutableMap()
        p.show?.forEach { (k, v) ->
            if (k != "continue" && HomeSection.byKey(k) != null) rawShow[k] = v
        }

        val rowIds = RowMode.entries.map { it.id }
        val row = when {
            p.row in rowIds -> p.row!!
            p.show?.get("continue") == false -> RowMode.OFF.id
            else -> defaults.row
        }

        val pinned = (p.pinned ?: defaults.pinned).filter { it in allApps }.distinct()
        val recent = (p.recent ?: defaults.recent).filter { it.name in allApps }.take(MAX_RECENT)

        return ProfileSettings(
            theme = theme,
            motion = motion,
            pattern = pattern,
            psize = psize,
            h24 = p.h24 ?: defaults.h24,
            unit = unit,
            dayThemes = dayThemes,
            ambient = p.ambient ?: defaults.ambient,
            shift = p.shift ?: defaults.shift,
            wind = p.wind ?: defaults.wind,
            quietFrom = p.quietFrom ?: defaults.quietFrom,
            quietTo = p.quietTo ?: defaults.quietTo,
            breakAfter = p.breakAfter ?: defaults.breakAfter,
            order = order,
            hidden = hidden,
            added = added,
            icons = icons,
            row = row,
            pinned = pinned,
            recent = recent,
            show = rawShow,
            backStartsAmbient = p.backStartsAmbient ?: defaults.backStartsAmbient,
            showAllApps = showAllApps,
        )
    }

    /**
     * Compute a minimal [ProfileSettingsPatch] holding only fields that differ from [defaults].
     */
    fun settingsDiff(defaults: ProfileSettings, current: ProfileSettings): ProfileSettingsPatch {
        val showDiff = current.show.filter { (k, v) -> defaults.show[k] != v }.takeIf { it.isNotEmpty() }
        return ProfileSettingsPatch(
            theme = current.theme.takeIf { it != defaults.theme },
            motion = current.motion.takeIf { it != defaults.motion },
            pattern = current.pattern.takeIf { it != defaults.pattern },
            psize = current.psize.takeIf { it != defaults.psize },
            h24 = current.h24.takeIf { it != defaults.h24 },
            unit = current.unit.takeIf { it != defaults.unit },
            dayThemes = current.dayThemes.takeIf { it != defaults.dayThemes },
            ambient = current.ambient.takeIf { it != defaults.ambient },
            shift = current.shift.takeIf { it != defaults.shift },
            wind = current.wind.takeIf { it != defaults.wind },
            quietFrom = current.quietFrom.takeIf { it != defaults.quietFrom },
            quietTo = current.quietTo.takeIf { it != defaults.quietTo },
            breakAfter = current.breakAfter.takeIf { it != defaults.breakAfter },
            order = current.order.takeIf { it != defaults.order },
            hidden = current.hidden.takeIf { it != defaults.hidden },
            added = current.added.takeIf { it != defaults.added },
            icons = current.icons.takeIf { it != defaults.icons },
            row = current.row.takeIf { it != defaults.row },
            pinned = current.pinned.takeIf { it != defaults.pinned },
            recent = current.recent.takeIf { it != defaults.recent },
            show = showDiff,
            backStartsAmbient = current.backStartsAmbient.takeIf { it != defaults.backStartsAmbient },
            showAllApps = current.showAllApps.takeIf { it != defaults.showAllApps },
        )
    }

    fun ProfileSettingsPatch.isEmpty(): Boolean = this == ProfileSettingsPatch()

    fun cleanAdded(added: List<AddedApp>?, builtIn: List<String> = emptyList()): List<AddedApp> {
        val out = mutableListOf<AddedApp>()
        for (a in added.orEmpty()) {
            val name = a.name.trim().take(24)
            if (a.id.isBlank() || name.isEmpty()) continue
            if (name in builtIn || out.any { it.name == name || it.id == a.id }) continue
            out += AddedApp(id = a.id, name = name)
        }
        return out
    }

    /**
     * Swap an app tile with its visible neighbour (`dir` = 'l' or 'r'). Hidden apps keep their place.
     */
    fun moveTile(order: List<String>, hidden: List<String>, name: String, dir: Char): List<String> {
        val out = order.toMutableList()
        val visible = out.filter { it !in hidden }
        val i = visible.indexOf(name)
        val j = i + if (dir == 'l') -1 else 1
        if (i < 0 || j < 0 || j >= visible.size) return out
        val a = out.indexOf(visible[i])
        val b = out.indexOf(visible[j])
        val tmp = out[a]
        out[a] = out[b]
        out[b] = tmp
        return out
    }

    fun recordRecent(recent: List<RecentEntry>, name: String, nowMs: Long = System.currentTimeMillis()): List<RecentEntry> =
        (listOf(RecentEntry(name, nowMs)) + recent.filter { it.name != name }).take(MAX_RECENT)

    fun rowApps(s: ProfileSettings): List<RecentEntry> {
        val live = { n: String -> n in s.order && n !in s.hidden }
        return when (s.row) {
            RowMode.RECENT.id -> s.recent.filter { live(it.name) }
            RowMode.PINNED.id -> s.pinned.filter(live).map { RecentEntry(it, 0L) }
            else -> emptyList()
        }
    }

    fun agoText(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val min = kotlin.math.max(0.0, ((nowMs - timestampMs) / 60_000.0)).roundToInt()
        if (min < 1) return "Just now"
        if (min < 60) return "$min min ago"
        val h = (min / 60.0).roundToInt()
        if (h < 24) return "$h h ago"
        val d = (h / 24.0).roundToInt()
        return if (d == 1) "Yesterday" else "$d days ago"
    }

    fun isLongSession(seconds: Long, enabled: Boolean, thresholdSeconds: Long = 7200L): Boolean =
        enabled && thresholdSeconds > 0 && seconds >= thresholdSeconds

    fun isQuietHour(hour: Int, enabled: Boolean, fromHour: Int = 22, toHour: Int = 5): Boolean {
        if (!enabled || fromHour == toHour) return false
        return if (fromHour < toHour) hour in fromHour until toHour else hour >= fromHour || hour < toHour
    }

    fun sessionStart(startMs: Long, lastTickMs: Long, nowMs: Long, gapMs: Long = 10L * 60 * 1000): Long =
        if (lastTickMs > 0L && nowMs - lastTickMs > gapMs) nowMs else startMs

    private val SHIFT_PATH = listOf(
        0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1,
    )

    fun pixelShift(stepIndex: Int, stepPx: Int = 4): Pair<Int, Int> {
        val idx = ((stepIndex % SHIFT_PATH.size) + SHIFT_PATH.size) % SHIFT_PATH.size
        val (x, y) = SHIFT_PATH[idx]
        return (x * stepPx) to (y * stepPx)
    }

    fun ambientNudge(randomValue: () -> Double = { Random.nextDouble() }, rangeX: Int = 130, rangeY: Int = 100): Pair<Int, Int> {
        val x = (randomValue() * rangeX * 2 - rangeX).roundToInt()
        val y = (randomValue() * rangeY * 2 - rangeY).roundToInt()
        return x to y
    }

    fun <T> cycle(list: List<T>, current: T): T {
        if (list.isEmpty()) return current
        val i = list.indexOf(current)
        return list[(i + 1) % list.size]
    }

    // ---- profiles ----

    private val PIN_REGEX = Regex("""^\d{4}$""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun validPin(pin: String?): Boolean = pin != null && PIN_REGEX.matches(pin)

    fun needsPin(from: ProfileInfo?, to: ProfileInfo?, pin: String?): Boolean =
        validPin(pin) && from != null && from.kids && !(to != null && to.kids)

    fun cleanName(name: String?): String =
        (name ?: "").replace(MULTI_SPACE_REGEX, " ").trim().take(16)

    fun newProfileId(profiles: List<ProfileInfo>): String {
        val ids = profiles.map { it.id }.toSet()
        var n = profiles.size + 1
        while ("p$n" in ids) n++
        return "p$n"
    }

    private fun grownUpsCount(profiles: List<ProfileInfo>): Int = profiles.count { !it.kids }

    fun canRemoveProfile(profiles: List<ProfileInfo>, id: String, currentId: String): Boolean {
        val p = profiles.firstOrNull { it.id == id } ?: return false
        return id != currentId && profiles.size > 1 && (p.kids || grownUpsCount(profiles) > 1)
    }

    fun canToggleKids(profiles: List<ProfileInfo>, id: String): Boolean {
        val p = profiles.firstOrNull { it.id == id } ?: return false
        return p.kids || grownUpsCount(profiles) > 1
    }

    /**
     * Normalize a loaded [HalftoneStore] so it always has at least one profile, a valid
     * active profile ID, and the current [SETTINGS_VERSION].
     */
    fun normalizeStore(rawStore: HalftoneStore): HalftoneStore {
        val profiles = rawStore.profiles.ifEmpty { defaultProfiles() }
        val cur = if (profiles.any { it.id == rawStore.cur }) rawStore.cur else profiles.first().id
        return rawStore.copy(v = SETTINGS_VERSION, cur = cur, profiles = profiles)
    }

    fun decodeStoreOrFresh(rawJson: String?): HalftoneStore {
        if (rawJson.isNullOrBlank()) return HalftoneStore()
        return runCatching {
            val decoded = json.decodeFromString<HalftoneStore>(rawJson)
            normalizeStore(decoded)
        }.getOrElse { HalftoneStore() }
    }

    fun encodeStore(store: HalftoneStore): String = json.encodeToString(store)

    fun exportSettings(store: HalftoneStore, exportedIso: String): String =
        backupExportJson.encodeToString(
            HalftoneBackupFile(
                kind = BACKUP_KIND,
                version = SETTINGS_VERSION,
                exported = exportedIso,
                settings = store,
            ),
        )

    fun importSettings(rawJson: String): HalftoneStore {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: throw IllegalArgumentException("That file isn't a Halftone backup.")
        if (root["kind"]?.jsonPrimitive?.contentOrNull != BACKUP_KIND) {
            throw IllegalArgumentException("That file isn't a Halftone backup.")
        }
        val settingsObj = root["settings"] as? JsonObject
            ?: throw IllegalArgumentException("That file isn't a Halftone backup.")
        val version = settingsObj["v"]?.jsonPrimitive?.intOrNull
            ?: root["version"]?.jsonPrimitive?.intOrNull
            ?: SETTINGS_VERSION
        if (version > SETTINGS_VERSION) {
            throw IllegalArgumentException("That backup is from a newer Halftone. Update this TV first.")
        }
        val decoded = runCatching { json.decodeFromJsonElement<HalftoneStore>(settingsObj) }
            .getOrElse { throw IllegalArgumentException("That file isn't a Halftone backup.", it) }
        return normalizeStore(decoded.copy(v = version))
    }

    /** Scroll offset keeping a focused element within [margin] of the logical 1080p viewport. */
    fun scrollOffset(
        top: Float,
        bottom: Float,
        base: Float,
        offset: Float,
        viewport: Float = 1080f,
        margin: Float = 90f,
    ): Float {
        var off = offset
        if (base + bottom - off > viewport - margin) off = base + bottom - (viewport - margin)
        if (base + top - off < margin) off = kotlin.math.max(0f, base + top - margin)
        if (base + bottom <= viewport - margin) off = 0f
        return off
    }
}
