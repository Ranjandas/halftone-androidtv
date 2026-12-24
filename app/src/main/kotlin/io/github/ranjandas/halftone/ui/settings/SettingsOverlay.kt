package io.github.ranjandas.halftone.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.AVATARS
import io.github.ranjandas.halftone.core.ClockAndEdition
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.DayPartCalculator
import io.github.ranjandas.halftone.core.ForecastData
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.HalftoneTheme
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.HomeSection
import io.github.ranjandas.halftone.core.IconStyle
import io.github.ranjandas.halftone.core.MAX_PROFILES
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternResolver
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.RowMode
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.SunTimes
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.core.colorMix
import io.github.ranjandas.halftone.core.withAlpha
import io.github.ranjandas.halftone.data.AppAboutInfo
import io.github.ranjandas.halftone.ui.components.HalftoneDotShaderCache
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.components.HalftoneVectorIcon
import io.github.ranjandas.halftone.ui.components.QrCodeView
import io.github.ranjandas.halftone.ui.components.rememberTileIconColor
import io.github.ranjandas.halftone.ui.home.ProfileAvatarCircle
import io.github.ranjandas.halftone.ui.home.profileInkColor
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import kotlin.math.hypot

@OptIn(ExperimentalFoundationApi::class)
internal object SettingsBringIntoViewSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        if (containerSize <= 0f) return 0f
        val leadingEdge = offset
        val trailingEdge = offset + size
        val minMargin = (containerSize * 0.12f).coerceAtMost(88f)
        val targetLeading = containerSize * 0.28f
        return when {
            leadingEdge >= minMargin && trailingEdge <= containerSize - minMargin -> 0f
            size >= containerSize - 2f * minMargin -> leadingEdge - minMargin
            else -> leadingEdge - targetLeading
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SettingsOverlay(
    store: HalftoneStore,
    profile: ProfileInfo,
    settings: ProfileSettings,
    aboutInfo: AppAboutInfo,
    sunToday: SunTimes? = null,
    liveForecast: ForecastData? = null,
    previewPart: DayPart?,
    previewLate: Boolean,
    onUpdateSettings: ((ProfileSettings) -> ProfileSettings) -> Unit,
    onUpdateStore: ((HalftoneStore) -> HalftoneStore) -> Unit = {},
    onResetProfile: () -> Unit,
    onPreviewPartChange: (DayPart?) -> Unit,
    onPreviewLateChange: (Boolean) -> Unit,
    onOpenPlacePicker: () -> Unit = {},
    onOpenCalendarLink: () -> Unit = {},
    onOpenWho: () -> Unit = {},
    onOpenPinnedApps: () -> Unit = {},
    onOpenAddApps: () -> Unit = {},
    onOpenDreamSettings: () -> Unit = {},
    onStartAmbient: () -> Unit = {},
    onRenameProfile: (ProfileInfo) -> Unit = {},
    onAddProfile: () -> Unit = {},
    onConfigurePin: () -> Unit = {},
    onRemovePin: () -> Unit = {},
    onRemoveProfile: (ProfileInfo) -> Unit = {},
    onOpenBackupQr: () -> Unit = {},
    onBackupSaveFile: () -> Unit = {},
    onBackupLoadFile: () -> Unit = {},
    onBackupLoadLink: () -> Unit = {},
    homeOverrideEnabled: Boolean = true,
    onToggleHomeOverride: (Boolean) -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenStockLauncher: () -> Unit = {},
    onOpenHomeSettings: () -> Unit,
    onOpenDeviceSettings: () -> Unit,
    onFlash: () -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    restoreFocusTag: String? = null,
    onFocusRestored: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val motionMode = MotionMode.byId(settings.motion)
    val initialFocusRequester = remember { FocusRequester() }
    val openerRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun openerRequester(tag: String): FocusRequester =
        openerRequesters.getOrPut(tag) { FocusRequester() }
    val placeName = store.place?.name ?: SettingsLogic.DEFAULT_PLACE.name

    LaunchedEffect(restoreFocusTag) {
        val targetTag = restoreFocusTag
        if (targetTag != null) {
            val req = openerRequesters[targetTag]
            if (req == null || runCatching { req.requestFocus() }.isFailure) {
                runCatching { initialFocusRequester.requestFocus() }
            }
            onFocusRestored()
        } else {
            scrollState.scrollTo(0)
            runCatching { initialFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.dim)
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .width(1560.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .testTag("settings_panel"),
        ) {
            // Pinned Header — always visible inside the panel, never scrolled off or clipped over masthead
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp, vertical = 28.dp)
                    .testTag("settings_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text(
                        text = "Settings",
                        fontFamily = HalftoneTypography.Literata,
                        fontSize = 56.sp,
                        color = palette.ink,
                    )
                    Text(
                        text = "for ${profile.name}",
                        fontSize = 28.sp,
                        color = palette.soft,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HalftoneFocusable(
                        onClick = {
                            onResetProfile()
                            onFlash()
                            onToast("Reset ${profile.name} to defaults")
                        },
                        cornerRadius = 999.dp,
                        tinted = false,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("settings_reset"),
                    ) {
                        Text(
                            text = "Reset this profile",
                            fontSize = 26.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                        )
                    }

                    HalftoneFocusable(
                        onClick = onClose,
                        fillOverride = palette.ink,
                        contentColorOverride = palette.paper,
                        cornerRadius = 999.dp,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("settings_done"),
                    ) {
                        Text(
                            text = "Done",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(palette.rule),
            )

            CompositionLocalProvider(LocalBringIntoViewSpec provides SettingsBringIntoViewSpec) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 48.dp, vertical = 32.dp)
                        .testTag("settings_scroll_body"),
                    verticalArrangement = Arrangement.spacedBy(40.dp),
                ) {

            // 1. Theme (9 cards: Follows the day + 8 themes in a balanced 2-row grid)
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    "Theme",
                    fontSize = 28.sp,
                    color = palette.soft,
                    modifier = Modifier.semantics { heading() },
                )
                val themeCards: List<HalftoneTheme?> = listOf(null) + HalftoneThemes.ALL
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    themeCards.chunked(5).forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            rowCards.forEach { theme ->
                                if (theme == null) {
                                    val autoSelected = settings.theme == "auto"
                                    HalftoneFocusable(
                                        onClick = {
                                            onUpdateSettings { it.copy(theme = "auto") }
                                            onFlash()
                                        },
                                        cornerRadius = 22.dp,
                                        tinted = autoSelected,
                                        selected = autoSelected,
                                        motionMode = motionMode,
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(if (autoSelected) Modifier.focusRequester(initialFocusRequester) else Modifier)
                                            .testTag("theme_auto"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            FollowsDaySwatch(dayThemes = settings.dayThemes)
                                            Text(
                                                text = "Follows the day",
                                                fontSize = 24.sp,
                                                color = palette.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp),
                                            )
                                        }
                                    }
                                } else {
                                    val isSelected = settings.theme == theme.id
                                    HalftoneFocusable(
                                        onClick = {
                                            onUpdateSettings { it.copy(theme = theme.id) }
                                            onFlash()
                                        },
                                        accentColor = Color(theme.processArgb(0)),
                                        cornerRadius = 22.dp,
                                        tinted = isSelected,
                                        selected = isSelected,
                                        motionMode = motionMode,
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(if (isSelected) Modifier.focusRequester(initialFocusRequester) else Modifier)
                                            .testTag("theme_${theme.id}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            ThemeSwatchPreview(theme = theme)
                                            Text(
                                                text = theme.name,
                                                fontSize = 24.sp,
                                                color = palette.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(5 - rowCards.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (settings.theme == HalftoneThemes.CHRISTMAS.id || store.seasonalForAll) {
                    SegmentedPrefRow(
                        label = "Christmas for all profiles",
                        options = listOf("true" to "Whole household", "false" to "This profile only"),
                        currentValue = store.seasonalForAll.toString(),
                        testPrefix = "pref_seasonal_all",
                        motionMode = motionMode,
                        onSelect = { valId ->
                            val enableAll = valId == "true"
                            onUpdateStore { it.copy(seasonalForAll = enableAll) }
                            onFlash()
                        },
                    )
                }
            }

            // 2. Wallpaper pattern (8 cards)
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Wallpaper pattern",
                    fontSize = 28.sp,
                    color = palette.soft,
                    modifier = Modifier.semantics { heading() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    WallpaperPattern.entries.forEach { pat ->
                        val isSelected = settings.pattern == pat.id
                        val resolved = PatternResolver.resolvePattern(
                            choice = pat,
                            weatherIcon = liveForecast?.i ?: "pc",
                            baseRotationDeg = pat.defaultRotationDeg,
                            isDay = liveForecast?.isDay ?: true,
                        )
                        HalftoneFocusable(
                            onClick = {
                                onUpdateSettings { it.copy(pattern = pat.id) }
                                onFlash()
                            },
                            cornerRadius = 18.dp,
                            tinted = isSelected,
                            selected = isSelected,
                            motionMode = motionMode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pattern_${pat.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PatternMiniPreview(
                                    pattern = resolved.pattern,
                                    rotationDeg = resolved.rotationDeg,
                                )
                                Text(
                                    text = pat.label,
                                    fontSize = 22.sp,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Show on home screen (4-column grid of toggle switches)
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    "Show on home screen",
                    fontSize = 28.sp,
                    color = palette.soft,
                    modifier = Modifier.semantics { heading() },
                )
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    HomeSection.entries.chunked(4).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            rowItems.forEachIndexed { colIdx, sec ->
                                val isOn = settings.show[sec.key] != false
                                val hi = palette.processColor(rowIdx * 4 + colIdx)
                                HalftoneFocusable(
                                    onClick = {
                                        onUpdateSettings { s ->
                                            s.copy(show = s.show + (sec.key to !isOn))
                                        }
                                    },
                                    accentColor = hi,
                                    cornerRadius = 22.dp,
                                    tinted = false,
                                    motionMode = motionMode,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { stateDescription = if (isOn) "On" else "Off" }
                                        .testTag("toggle_${sec.key}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = sec.label,
                                            fontSize = 24.sp,
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        HalftoneTogglePill(checked = isOn, motionMode = motionMode)
                                    }
                                }
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 5. Preferences (2-column grid)
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    "Preferences",
                    fontSize = 28.sp,
                    color = palette.soft,
                    modifier = Modifier.semantics { heading() },
                )
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    PreferencePairRow(
                        left = {
                            val isChristmasTheme = settings.theme == HalftoneThemes.CHRISTMAS.id
                            val motionOptions = if (isChristmasTheme) {
                                listOf(MotionMode.STILL, MotionMode.CALM).map { it.id to it.label }
                            } else {
                                MotionMode.entries.map { it.id to it.label }
                            }
                            val currentMotionVal = if (isChristmasTheme && settings.motion == MotionMode.EINK.id) {
                                MotionMode.CALM.id
                            } else {
                                settings.motion
                            }
                            SegmentedPrefRow(
                                label = "Wallpaper motion",
                                options = motionOptions,
                                currentValue = currentMotionVal,
                                testPrefix = "pref_motion",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(motion = valId) } },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "Pattern size",
                                options = PatternSize.entries.map { it.id to it.label },
                                currentValue = settings.psize,
                                testPrefix = "pref_psize",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(psize = valId) } },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "Clock",
                                options = listOf("false" to "12-hour", "true" to "24-hour"),
                                currentValue = settings.h24.toString(),
                                testPrefix = "pref_h24",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(h24 = valId == "true") } },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "Temperature",
                                options = listOf("C" to "°C", "F" to "°F"),
                                currentValue = settings.unit,
                                testPrefix = "pref_unit",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(unit = valId) } },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "App icons",
                                options = IconStyle.entries.map { it.id to it.label },
                                currentValue = settings.icons,
                                testPrefix = "pref_icons",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(icons = valId) } },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "Back on Home",
                                options = listOf("false" to "Stay", "true" to "Ambient"),
                                currentValue = settings.backStartsAmbient.toString(),
                                testPrefix = "pref_back_ambient",
                                motionMode = motionMode,
                                onSelect = { valId ->
                                    onUpdateSettings { it.copy(backStartsAmbient = valId == "true") }
                                },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Hidden apps", fontSize = 26.sp, color = palette.ink)
                                if (settings.hidden.isNotEmpty()) {
                                    HalftoneFocusable(
                                        onClick = {
                                            val count = settings.hidden.size
                                            onUpdateSettings { it.copy(hidden = emptyList()) }
                                            onToast("Restored $count hidden app${if (count == 1) "" else "s"}")
                                        },
                                        cornerRadius = 999.dp,
                                        tinted = false,
                                        motionMode = motionMode,
                                        modifier = Modifier.testTag("unhide_apps"),
                                    ) {
                                        Text(
                                            text = "Show ${settings.hidden.size} hidden",
                                            fontSize = 23.sp,
                                            color = palette.ink,
                                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "None hidden",
                                        fontSize = 23.sp,
                                        color = palette.soft,
                                        modifier = Modifier.testTag("none_hidden"),
                                    )
                                }
                            }
                        },
                        right = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Device", fontSize = 26.sp, color = palette.ink)
                                HalftoneFocusable(
                                    onClick = onOpenDeviceSettings,
                                    cornerRadius = 999.dp,
                                    tinted = false,
                                    motionMode = motionMode,
                                    modifier = Modifier.testTag("open_android_settings"),
                                ) {
                                    Text(
                                        text = "Android TV settings",
                                        fontSize = 23.sp,
                                        color = palette.ink,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        },
                    )
                    PreferencePairRow(
                        left = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Weather location", fontSize = 26.sp, color = palette.ink)
                                HalftoneFocusable(
                                    onClick = onOpenPlacePicker,
                                    cornerRadius = 999.dp,
                                    tinted = false,
                                    motionMode = motionMode,
                                    modifier = Modifier
                                        .focusRequester(openerRequester("open_place_picker"))
                                        .testTag("open_place_picker"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        HalftoneVectorIcon(
                                            key = "pin",
                                            tint = rememberTileIconColor(palette.accent),
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Text(
                                            text = "$placeName · Change",
                                            fontSize = 23.sp,
                                            color = palette.ink,
                                        )
                                    }
                                }
                            }
                        },
                        right = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Calendar line", fontSize = 26.sp, color = palette.ink)
                                HalftoneFocusable(
                                    onClick = onOpenCalendarLink,
                                    cornerRadius = 999.dp,
                                    tinted = false,
                                    motionMode = motionMode,
                                    modifier = Modifier
                                        .focusRequester(openerRequester("open_calendar_link"))
                                        .testTag("open_calendar_link"),
                                ) {
                                    Text(
                                        text = if (!store.calendar.isNullOrBlank()) {
                                            "Linked · Change"
                                        } else {
                                            "Add iCal link"
                                        },
                                        fontSize = 23.sp,
                                        color = palette.ink,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        },
                    )
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "Ask who's watching at start",
                                options = listOf("false" to "No", "true" to "Yes"),
                                currentValue = store.ask.toString(),
                                testPrefix = "pref_ask",
                                motionMode = motionMode,
                                onSelect = { valId ->
                                    onUpdateStore { s -> s.copy(ask = valId == "true") }
                                },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "First row",
                                options = RowMode.entries.map { it.id to it.label },
                                currentValue = settings.row,
                                testPrefix = "pref_row",
                                motionMode = motionMode,
                                onSelect = { valId ->
                                    onUpdateSettings { it.copy(row = valId) }
                                },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "Show all installed apps",
                                options = listOf("true" to "On", "false" to "Off"),
                                currentValue = settings.showAllApps.toString(),
                                testPrefix = "pref_show_all_apps",
                                motionMode = motionMode,
                                onSelect = { valId ->
                                    onUpdateSettings { it.copy(showAllApps = valId == "true") }
                                },
                            )
                        },
                        right = {
                            if (!settings.showAllApps) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Apps on the home screen", fontSize = 26.sp, color = palette.ink)
                                    HalftoneFocusable(
                                        onClick = onOpenAddApps,
                                        cornerRadius = 999.dp,
                                        tinted = false,
                                        motionMode = motionMode,
                                        modifier = Modifier
                                            .focusRequester(openerRequester("open_add_apps"))
                                            .testTag("open_add_apps"),
                                    ) {
                                        Text(
                                            text = "Add an app",
                                            fontSize = 23.sp,
                                            color = palette.ink,
                                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "All installed apps appear automatically. Hold OK on any tile to reorder or hide.",
                                    fontSize = 21.sp,
                                    color = palette.soft,
                                    modifier = Modifier.testTag("all_apps_auto_hint"),
                                )
                            }
                        },
                    )
                    if (settings.row == RowMode.PINNED.id) {
                        PreferencePairRow(
                            left = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Pinned apps", fontSize = 26.sp, color = palette.ink)
                                    HalftoneFocusable(
                                        onClick = onOpenPinnedApps,
                                        cornerRadius = 999.dp,
                                        tinted = false,
                                        motionMode = motionMode,
                                        modifier = Modifier
                                            .focusRequester(openerRequester("open_pinned_apps"))
                                            .testTag("open_pinned_apps"),
                                    ) {
                                        Text(
                                            text = if (settings.pinned.isNotEmpty()) {
                                                "${settings.pinned.size} pinned · Change"
                                            } else {
                                                "Choose apps"
                                            },
                                            fontSize = 23.sp,
                                            color = palette.ink,
                                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                        )
                                    }
                                }
                            },
                            right = {},
                        )
                    }
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "Pixel shift (OLED care)",
                                options = listOf("true" to "On", "false" to "Off"),
                                currentValue = settings.shift.toString(),
                                testPrefix = "pref_shift",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(shift = valId == "true") } },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "Ambient mode after",
                                options = listOf("off" to "Never", "1" to "1 min", "5" to "5 min", "15" to "15 min"),
                                currentValue = settings.ambient,
                                testPrefix = "pref_ambient",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(ambient = valId) } },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "Gentle wind-down",
                                options = listOf("true" to "On", "false" to "Off"),
                                currentValue = settings.wind.toString(),
                                testPrefix = "pref_wind",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(wind = valId == "true") } },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "Quiet hours from",
                                options = listOf("20" to "8 pm", "21" to "9 pm", "22" to "10 pm", "23" to "11 pm", "0" to "12 am"),
                                currentValue = settings.quietFrom,
                                testPrefix = "pref_quiet_from",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(quietFrom = valId) } },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            SegmentedPrefRow(
                                label = "Quiet hours until",
                                options = listOf("5" to "5 am", "6" to "6 am", "7" to "7 am", "8" to "8 am"),
                                currentValue = settings.quietTo,
                                testPrefix = "pref_quiet_to",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(quietTo = valId) } },
                            )
                        },
                        right = {
                            SegmentedPrefRow(
                                label = "Break reminder after",
                                options = listOf("60" to "1 h", "90" to "1½ h", "120" to "2 h", "180" to "3 h", "0" to "Never"),
                                currentValue = settings.breakAfter,
                                testPrefix = "pref_break_after",
                                motionMode = motionMode,
                                onSelect = { valId -> onUpdateSettings { it.copy(breakAfter = valId) } },
                            )
                        },
                    )
                    PreferencePairRow(
                        left = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Screensaver", fontSize = 26.sp, color = palette.ink)
                                HalftoneFocusable(
                                    onClick = onOpenDreamSettings,
                                    cornerRadius = 999.dp,
                                    tinted = false,
                                    motionMode = motionMode,
                                    modifier = Modifier.testTag("open_dream_settings"),
                                ) {
                                    Text(
                                        text = "Android TV screensaver",
                                        fontSize = 23.sp,
                                        color = palette.ink,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        },
                        right = {},
                    )
                }
            }

            // 6. Profiles management
            var armedRemoveProfileId by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(armedRemoveProfileId) {
                if (armedRemoveProfileId != null) {
                    delay(4000L)
                    armedRemoveProfileId = null
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    "Profiles",
                    fontSize = 28.sp,
                    color = palette.soft,
                    modifier = Modifier.semantics { heading() },
                )

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    store.profiles.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_row_${p.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            ProfileAvatarCircle(profile = p, sizeDp = 64)
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = palette.ink, fontWeight = FontWeight.Medium)) {
                                        append(p.name)
                                    }
                                    if (p.kids && p.name != "Kids") {
                                        withStyle(SpanStyle(color = palette.soft, fontSize = 22.sp)) {
                                            append(" · Kids")
                                        }
                                    }
                                    if (p.id == store.cur) {
                                        withStyle(SpanStyle(color = palette.soft, fontSize = 22.sp)) {
                                            append(" · on now")
                                        }
                                    }
                                },
                                fontSize = 26.sp,
                                modifier = Modifier.weight(1f),
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SettingsActionPill(
                                    label = "Rename",
                                    tag = "prof_rename_${p.id}",
                                    motionMode = motionMode,
                                    onClick = { onRenameProfile(p) },
                                )
                                SettingsActionPill(
                                    label = "Picture",
                                    tag = "prof_avatar_${p.id}",
                                    motionMode = motionMode,
                                    onClick = {
                                        onUpdateStore { s ->
                                            s.copy(
                                                profiles = s.profiles.map {
                                                    if (it.id == p.id) {
                                                        it.copy(avatar = SettingsLogic.cycle(AVATARS, it.avatar))
                                                    } else {
                                                        it
                                                    }
                                                },
                                            )
                                        }
                                    },
                                )
                                SettingsActionPill(
                                    label = "Colour",
                                    accentColor = profileInkColor(p.ink + 1, palette.isDark),
                                    tag = "prof_ink_${p.id}",
                                    motionMode = motionMode,
                                    onClick = {
                                        onUpdateStore { s ->
                                            s.copy(
                                                profiles = s.profiles.map {
                                                    if (it.id == p.id) it.copy(ink = (it.ink + 1) % 5) else it
                                                },
                                            )
                                        }
                                    },
                                )
                                if (SettingsLogic.canToggleKids(store.profiles, p.id)) {
                                    SettingsActionPill(
                                        label = if (p.kids) "Not Kids" else "Make Kids",
                                        tag = "prof_kids_${p.id}",
                                        motionMode = motionMode,
                                        onClick = {
                                            onUpdateStore { s ->
                                                s.copy(
                                                    profiles = s.profiles.map {
                                                        if (it.id == p.id) it.copy(kids = !it.kids) else it
                                                    },
                                                )
                                            }
                                            onFlash()
                                        },
                                    )
                                }
                                if (SettingsLogic.canRemoveProfile(store.profiles, p.id, store.cur)) {
                                    val isArmedRemove = armedRemoveProfileId == p.id
                                    SettingsActionPill(
                                        label = if (isArmedRemove) "Press OK again to remove" else "Remove",
                                        tag = "prof_remove_${p.id}",
                                        motionMode = motionMode,
                                        accentColor = if (isArmedRemove) palette.c1 else palette.accent,
                                        tinted = isArmedRemove,
                                        onFocusChanged = { focused ->
                                            if (!focused && armedRemoveProfileId == p.id) {
                                                armedRemoveProfileId = null
                                            }
                                        },
                                        onClick = {
                                            if (armedRemoveProfileId != p.id) {
                                                armedRemoveProfileId = p.id
                                            } else {
                                                armedRemoveProfileId = null
                                                onRemoveProfile(p)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (store.profiles.size < MAX_PROFILES) {
                        SettingsActionPill(
                            label = "Add a profile",
                            tag = "prof_add",
                            motionMode = motionMode,
                            onClick = onAddProfile,
                        )
                    }
                    SettingsActionPill(
                        label = if (SettingsLogic.validPin(store.pin)) "Change Kids PIN" else "Set a Kids PIN",
                        tag = "prof_pin",
                        motionMode = motionMode,
                        onClick = onConfigurePin,
                    )
                    if (SettingsLogic.validPin(store.pin)) {
                        SettingsActionPill(
                            label = "Remove PIN",
                            tag = "prof_nopin",
                            motionMode = motionMode,
                            onClick = onRemovePin,
                        )
                    }
                    Text(
                        text = if (SettingsLogic.validPin(store.pin)) {
                            "Leaving a Kids profile, or opening settings in one, needs the PIN."
                        } else {
                            "With a PIN, Kids can't switch profile or open settings on their own."
                        },
                        fontSize = 22.sp,
                        color = palette.soft,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }

            // 7. Back up and restore
            var armedRestore by remember { mutableStateOf(false) }
            LaunchedEffect(armedRestore) {
                if (armedRestore) {
                    delay(4000L)
                    armedRestore = false
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Back up and restore",
                        fontSize = 28.sp,
                        color = palette.soft,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "Every profile and setting in one file, to keep or to copy to another TV. Loading one replaces everything here.",
                        fontSize = 22.sp,
                        color = palette.soft,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HalftoneFocusable(
                        onClick = {
                            armedRestore = false
                            onOpenBackupQr()
                        },
                        cornerRadius = 999.dp,
                        tinted = false,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("backup_qr"),
                    ) {
                        Text(
                            text = "Phone or computer (QR)",
                            fontSize = 23.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                    HalftoneFocusable(
                        onClick = {
                            armedRestore = false
                            onBackupSaveFile()
                        },
                        cornerRadius = 999.dp,
                        tinted = false,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("backup_save_file"),
                    ) {
                        Text(
                            text = "Save to file",
                            fontSize = 23.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                    HalftoneFocusable(
                        onClick = {
                            if (!armedRestore) {
                                armedRestore = true
                            } else {
                                armedRestore = false
                                onBackupLoadFile()
                            }
                        },
                        cornerRadius = 999.dp,
                        tinted = armedRestore,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("backup_load_file"),
                    ) {
                        Text(
                            text = if (armedRestore) {
                                "Press OK again to replace all settings"
                            } else {
                                "Load from file"
                            },
                            fontSize = 23.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                    HalftoneFocusable(
                        onClick = {
                            armedRestore = false
                            onBackupLoadLink()
                        },
                        cornerRadius = 999.dp,
                        tinted = false,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("backup_load_link"),
                    ) {
                        Text(
                            text = "Load from a web link",
                            fontSize = 23.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            // 8. Try it out (non-persisted previews)
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Try it out",
                        fontSize = 28.sp,
                        color = palette.soft,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text("Preview controls. They are not saved.", fontSize = 22.sp, color = palette.soft)
                }
                PreferencePairRow(
                    left = {
                        SegmentedPrefRow(
                            label = "Time of day",
                            options = listOf(
                                "live" to "Live",
                                "dawn" to "Dawn",
                                "day" to "Day",
                                "golden" to "Golden",
                                "night" to "Night",
                            ),
                            currentValue = previewPart?.key ?: "live",
                            testPrefix = "prev_part",
                            motionMode = motionMode,
                            onSelect = { key ->
                                onPreviewPartChange(if (key == "live") null else DayPart.byKey(key))
                                onFlash()
                            },
                        )
                    },
                    right = {
                        SegmentedPrefRow(
                            label = "Session length",
                            options = listOf("false" to "Live", "true" to "Past the reminder"),
                            currentValue = previewLate.toString(),
                            testPrefix = "prev_late",
                            motionMode = motionMode,
                            onSelect = { v -> onPreviewLateChange(v == "true") },
                        )
                    },
                )
                PreferencePairRow(
                    left = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Profiles", fontSize = 26.sp, color = palette.ink)
                            HalftoneFocusable(
                                onClick = onOpenWho,
                                cornerRadius = 999.dp,
                                tinted = false,
                                motionMode = motionMode,
                                modifier = Modifier
                                    .focusRequester(openerRequester("open_who_from_settings"))
                                    .testTag("open_who_from_settings"),
                            ) {
                                Text(
                                    text = "Switch profile",
                                    fontSize = 23.sp,
                                    color = palette.ink,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                )
                            }
                        }
                    },
                    right = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Ambient mode", fontSize = 26.sp, color = palette.ink)
                            HalftoneFocusable(
                                onClick = onStartAmbient,
                                cornerRadius = 999.dp,
                                tinted = false,
                                motionMode = motionMode,
                                modifier = Modifier.testTag("start_ambient_now"),
                            ) {
                                Text(
                                    text = "Start now",
                                    fontSize = 23.sp,
                                    color = palette.ink,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                )
                            }
                        }
                    },
                )
            }

            // 8. Default launcher (no ADB)
            DefaultLauncherSection(
                aboutInfo = aboutInfo,
                homeOverrideEnabled = homeOverrideEnabled,
                motionMode = motionMode,
                onToggleHomeOverride = onToggleHomeOverride,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenHomeSettings = onOpenHomeSettings,
                onOpenStockLauncher = onOpenStockLauncher,
            )

                // 9. About Halftone
                AboutHalftoneSection(
                    aboutInfo = aboutInfo,
                    homeOverrideEnabled = homeOverrideEnabled,
                    motionMode = motionMode,
                    onOpenHomeSettings = onOpenHomeSettings,
                )
            }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(palette.rule),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp, vertical = 14.dp)
                    .testTag("settings_remote_hints"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Arrows move · OK changes · Back saves and closes",
                    fontSize = 20.sp,
                    color = palette.soft,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultLauncherSection(
    aboutInfo: AppAboutInfo,
    homeOverrideEnabled: Boolean,
    motionMode: MotionMode,
    onToggleHomeOverride: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenStockLauncher: () -> Unit,
) {
    val palette = LocalHalftonePalette.current
    val statusText = when {
        aboutInfo.isDefaultHomeLauncher -> "Active default launcher"
        aboutInfo.isAccessibilityHomeEnabled && homeOverrideEnabled -> "Active via Accessibility"
        aboutInfo.isAccessibilityHomeEnabled -> "Accessibility enabled (paused)"
        else -> "Not enabled yet"
    }

    Column(
        modifier = Modifier.testTag("default_launcher_section"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Default launcher (no ADB)",
                fontSize = 28.sp,
                color = palette.soft,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Make Halftone open on the Home button without ADB — open Accessibility Settings, choose Halftone Home Button, and enable it. Halftone never reads screen contents.",
                fontSize = 22.sp,
                color = palette.soft,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card)
                .border(2.dp, palette.rule, RoundedCornerShape(24.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Home button takeover",
                        fontFamily = HalftoneTypography.Literata,
                        fontSize = 28.sp,
                        color = palette.ink,
                    )
                    Text(
                        text = "Status: $statusText",
                        fontSize = 22.sp,
                        color = palette.soft,
                        modifier = Modifier.testTag("home_takeover_status"),
                    )
                }

                HalftoneFocusable(
                    onClick = { onToggleHomeOverride(!homeOverrideEnabled) },
                    selected = homeOverrideEnabled,
                    cornerRadius = 999.dp,
                    tinted = true,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("home_override_toggle"),
                ) {
                    Text(
                        text = if (homeOverrideEnabled) "Override: On" else "Override: Off",
                        fontSize = 22.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HalftoneFocusable(
                    onClick = onOpenAccessibilitySettings,
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("open_accessibility_settings"),
                ) {
                    Text(
                        text = "Open Accessibility Settings",
                        fontSize = 22.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }

                HalftoneFocusable(
                    onClick = onOpenHomeSettings,
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("open_home_settings_launcher"),
                ) {
                    Text(
                        text = "Home app settings",
                        fontSize = 22.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    )
                }

                HalftoneFocusable(
                    onClick = onOpenStockLauncher,
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("open_stock_launcher"),
                ) {
                    Text(
                        text = "Open stock launcher (15s pause)",
                        fontSize = 22.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutHalftoneSection(
    aboutInfo: AppAboutInfo,
    homeOverrideEnabled: Boolean,
    motionMode: MotionMode,
    onOpenHomeSettings: () -> Unit,
) {
    val palette = LocalHalftonePalette.current

    Column(
        modifier = Modifier.testTag("about_section"),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "About Halftone",
                fontSize = 28.sp,
                color = palette.soft,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Version, build date, launcher status, hardware renderer, and privacy summary.",
                fontSize = 22.sp,
                color = palette.soft,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Card 1: Build info
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.card)
                    .border(2.dp, palette.rule, RoundedCornerShape(24.dp))
                    .padding(28.dp)
                    .testTag("about_build_card"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Build info",
                    fontFamily = HalftoneTypography.Literata,
                    fontSize = 30.sp,
                    color = palette.ink,
                )
                AboutInfoRow("Version", "v${aboutInfo.versionName} (${aboutInfo.versionCode})")
                AboutInfoRow("Build date", aboutInfo.buildDate)
                AboutInfoRow("Timestamp", aboutInfo.buildTimestamp)
                AboutInfoRow("Git commit", aboutInfo.gitSha)
                AboutInfoRow("Build type", aboutInfo.buildType)
            }

            // Card 2: Device & launcher status
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.card)
                    .border(2.dp, palette.rule, RoundedCornerShape(24.dp))
                    .padding(28.dp)
                    .testTag("about_device_card"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Device & launcher",
                        fontFamily = HalftoneTypography.Literata,
                        fontSize = 30.sp,
                        color = palette.ink,
                    )
                    HalftoneFocusable(
                        onClick = onOpenHomeSettings,
                        cornerRadius = 999.dp,
                        tinted = false,
                        motionMode = motionMode,
                        modifier = Modifier.testTag("open_home_settings"),
                    ) {
                        Text(
                            text = "Home app settings",
                            fontSize = 20.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }
                AboutInfoRow(
                    "Default Home",
                    when {
                        aboutInfo.isDefaultHomeLauncher -> "Active default launcher"
                        aboutInfo.isAccessibilityHomeEnabled && homeOverrideEnabled -> "Active via Accessibility"
                        aboutInfo.isAccessibilityHomeEnabled -> "Accessibility enabled (paused)"
                        else -> "Not set as default"
                    },
                )
                AboutInfoRow("Device", aboutInfo.deviceModel)
                AboutInfoRow("Android TV", "Android ${aboutInfo.androidVersion} (API ${aboutInfo.apiLevel})")
                AboutInfoRow("Display", "${aboutInfo.displayResolution} @ ${aboutInfo.refreshRateHz} Hz")
                AboutInfoRow("Wallpaper GPU", aboutInfo.rendererKind.displayName)
            }
        }

        // Card 3: Privacy, credits & QR guide
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card)
                .border(2.dp, palette.rule, RoundedCornerShape(24.dp))
                .padding(28.dp)
                .testTag("about_privacy_card"),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Privacy, credits & user guide",
                    fontFamily = HalftoneTypography.Literata,
                    fontSize = 30.sp,
                    color = palette.ink,
                )
                Text(
                    text = "All settings stay on this TV. Literata and Figtree fonts ship offline under the SIL Open Font License. Zero ads, zero tracking, and zero telemetry.",
                    fontSize = 22.sp,
                    color = palette.ink,
                )
                Text(
                    text = "Weather forecasts use Open-Meteo (CC BY 4.0) with MET Norway fallback. Open-source software licensed under the MIT License.",
                    fontSize = 21.sp,
                    color = palette.soft,
                )
                Text(
                    text = "User guide: ${aboutInfo.guideUrl}",
                    fontSize = 20.sp,
                    color = palette.soft,
                )
                Text(
                    text = "Source & releases: ${aboutInfo.repoUrl}",
                    fontSize = 20.sp,
                    color = palette.soft,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QrCodeView(
                    content = aboutInfo.guideUrl,
                    sizeDp = 160.dp,
                    contentDescription = "QR code for Halftone User Guide",
                    modifier = Modifier.testTag("about_qr_code"),
                )
                Text(
                    text = "Scan for User Guide",
                    fontSize = 20.sp,
                    color = palette.soft,
                )
            }
        }
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    val palette = LocalHalftonePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 22.sp, color = palette.soft)
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            color = palette.ink,
        )
    }
}

@Composable
private fun FollowsDaySwatch(dayThemes: Map<String, String>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(2.dp, Color(0x1F000000), RoundedCornerShape(14.dp)),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            DayPart.entries.forEach { part ->
                val theme = HalftoneThemes.get(dayThemes[part.key] ?: part.defaultThemeId)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(theme.paperArgb)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(theme.processArgb(0))),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchPreview(theme: HalftoneTheme) {
    val paper = Color(theme.paperArgb)
    val ink = Color(theme.inkArgb)
    val blobOffsets = listOf(-20f to -30f, 50f to 0f, 0f to 40f, 90f to -20f)
    val dotPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(paper)
            .border(2.dp, Color(0x1F000000), RoundedCornerShape(14.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (theme.id == HalftoneThemes.CHRISTMAS.id) {
                val pine = Color(theme.processArgb(1))
                val holly = Color(theme.processArgb(0))
                val gold = Color(theme.processArgb(2))
                val slate = Color(theme.processArgb(3))
                // Soft sky tint & snowy pine tree
                drawCircle(color = gold.copy(alpha = 0.22f), radius = 58.dp.toPx(), center = Offset(size.width * 0.35f, 18.dp.toPx()))
                val tree = Path().apply {
                    moveTo(46.dp.toPx(), 18.dp.toPx())
                    lineTo(18.dp.toPx(), size.height - 6.dp.toPx())
                    lineTo(74.dp.toPx(), size.height - 6.dp.toPx())
                    close()
                }
                drawPath(tree, color = pine.copy(alpha = 0.85f))
                drawCircle(color = gold, radius = 5.5.dp.toPx(), center = Offset(46.dp.toPx(), 16.dp.toPx()))
                drawCircle(color = holly, radius = 4.dp.toPx(), center = Offset(38.dp.toPx(), 54.dp.toPx()))
                drawCircle(color = gold, radius = 3.5.dp.toPx(), center = Offset(54.dp.toPx(), 66.dp.toPx()))
                drawCircle(color = holly, radius = 3.5.dp.toPx(), center = Offset(34.dp.toPx(), 76.dp.toPx()))
                // Falling snow dots
                listOf(18f to 22f, 84f to 20f, 108f to 36f, 92f to 58f, 126f to 24f).forEach { (sx, sy) ->
                    drawCircle(color = slate.copy(alpha = 0.45f), radius = 2.6.dp.toPx(), center = Offset(sx.dp.toPx(), sy.dp.toPx()))
                }
            } else {
                for (i in 0 until 4) {
                    val (dx, dy) = blobOffsets[i]
                    val cx = dx.dp.toPx() + 55.dp.toPx()
                    val cy = dy.dp.toPx() + 55.dp.toPx()
                    drawCircle(
                        color = Color(withAlpha(theme.processArgb(i), 0.85f)),
                        radius = 55.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                }
            }
            // Subtle halftone dot screen overlay (cached BitmapShader)
            dotPaint.shader = HalftoneDotShaderCache.dotMatrixShader(
                stepPx = 7.dp.toPx(),
                dotRadiusPx = 1.6.dp.toPx(),
                colorArgb = paper.copy(alpha = 0.55f).toArgb(),
            )
            drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, dotPaint)
        }
        Text(
            text = "Aa",
            fontFamily = HalftoneTypography.Literata,
            fontWeight = FontWeight.Medium,
            fontSize = 40.sp,
            color = ink,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 6.dp),
        )
    }
}

@Composable
private fun PatternMiniPreview(
    pattern: WallpaperPattern,
    rotationDeg: Float,
) {
    val palette = LocalHalftonePalette.current
    val miniPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.paper)
            .border(2.dp, palette.rule, RoundedCornerShape(12.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(listOf(palette.c1, palette.c2, palette.c3)),
            )
            val step = 8.dp.toPx()
            val paper = palette.paper
            when (pattern) {
                WallpaperPattern.NONE, WallpaperPattern.WEATHER -> Unit
                WallpaperPattern.RIPPLE -> {
                    val cx = size.width * 0.42f
                    val cy = size.height * 0.46f
                    val maxR = hypot(size.width, size.height)
                    var r = step * 0.6f
                    while (r < maxR) {
                        drawCircle(
                            color = paper,
                            radius = r,
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = step * 0.5f),
                        )
                        r += step
                    }
                }
                else -> {
                    val shader = HalftoneDotShaderCache.miniPatternShader(
                        pattern = pattern,
                        stepPx = step,
                        paperArgb = paper.toArgb(),
                    )
                    if (shader != null) {
                        miniPaint.shader = shader
                        rotate(degrees = rotationDeg, pivot = center) {
                            val pad = size.width
                            drawContext.canvas.nativeCanvas.drawRect(
                                -pad,
                                -pad,
                                size.width + pad,
                                size.height + pad,
                                miniPaint,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HalftoneTogglePill(
    checked: Boolean,
    motionMode: MotionMode,
) {
    val palette = LocalHalftonePalette.current
    val trackBg = if (checked) {
        Color(colorMix(palette.accent.toArgb(), palette.paper.toArgb(), 0.42f))
    } else {
        Color.Transparent
    }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 39.dp else 5.dp,
        animationSpec = if (motionMode == MotionMode.STILL) tween(0) else tween(150),
        label = "thumbOffset",
    )

    Box(
        modifier = Modifier
            .size(width = 76.dp, height = 42.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(trackBg)
            .border(2.dp, palette.ink, RoundedCornerShape(99.dp)),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 5.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(if (checked) palette.ink else Color.Transparent)
                .border(2.dp, palette.ink, CircleShape),
        )
    }
}

private val LocalPrefCancelLeftEdge = androidx.compose.runtime.compositionLocalOf { true }
private val LocalPrefCancelRightEdge = androidx.compose.runtime.compositionLocalOf { true }

@Composable
private fun PreferencePairRow(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalPrefCancelLeftEdge provides true,
                LocalPrefCancelRightEdge provides false,
                content = left,
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalPrefCancelLeftEdge provides false,
                LocalPrefCancelRightEdge provides true,
                content = right,
            )
        }
    }
}

@Composable
private fun SegmentedPrefRow(
    label: String,
    options: List<Pair<String, String>>,
    currentValue: String,
    testPrefix: String,
    motionMode: MotionMode,
    onSelect: (String) -> Unit,
) {
    val palette = LocalHalftonePalette.current
    val cancelLeft = LocalPrefCancelLeftEdge.current
    val cancelRight = LocalPrefCancelRightEdge.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 26.sp, color = palette.ink)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(palette.card)
                .border(2.dp, palette.rule, RoundedCornerShape(999.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { index, (value, title) ->
                val active = currentValue == value
                val isFirst = index == 0
                val isLast = index == options.lastIndex
                HalftoneFocusable(
                    onClick = { onSelect(value) },
                    cornerRadius = 999.dp,
                    tinted = false,
                    selected = active,
                    motionMode = motionMode,
                    modifier = Modifier
                        .focusProperties {
                            if (isFirst && cancelLeft) {
                                left = FocusRequester.Cancel
                            }
                            if (isLast && cancelRight) {
                                right = FocusRequester.Cancel
                            }
                        }
                        .testTag("${testPrefix}_$value"),
                ) {
                    Text(
                        text = title,
                        fontSize = 22.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsActionPill(
    label: String,
    tag: String,
    motionMode: MotionMode,
    accentColor: Color = LocalHalftonePalette.current.accent,
    tinted: Boolean = false,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val palette = LocalHalftonePalette.current
    HalftoneFocusable(
        onClick = onClick,
        accentColor = accentColor,
        cornerRadius = 999.dp,
        tinted = tinted,
        motionMode = motionMode,
        onFocusChanged = onFocusChanged,
        modifier = Modifier.testTag(tag),
    ) {
        Text(
            text = label,
            fontSize = 22.sp,
            color = palette.ink,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}
