package io.github.ranjandas.halftone.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.ClockAndEdition
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.DayPartCalculator
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.HomeSection
import io.github.ranjandas.halftone.core.IconHalftone
import io.github.ranjandas.halftone.core.IconStyle
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.RowMode
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.SunTimes
import io.github.ranjandas.halftone.core.TvInputItem
import io.github.ranjandas.halftone.core.WeatherModel
import io.github.ranjandas.halftone.core.WeatherStatusState
import io.github.ranjandas.halftone.core.colorMix
import io.github.ranjandas.halftone.data.AndroidAppEntry
import io.github.ranjandas.halftone.data.WeatherUiState
import io.github.ranjandas.halftone.ui.components.HalftoneDotShaderCache
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.components.HalftoneIcons
import io.github.ranjandas.halftone.ui.components.HalftoneVectorIcon
import io.github.ranjandas.halftone.ui.components.LocalHalftoneFocused
import io.github.ranjandas.halftone.ui.components.rememberTileIconColor
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import io.github.ranjandas.halftone.ui.theme.STAGE_HEIGHT
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlinx.coroutines.launch

private val DATE_FORMATTER = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())

enum class HomeFocusTarget {
    DEFAULT,
    SETTINGS,
    PROFILES,
    WEATHER,
}

@Composable
fun HomeScreen(
    settings: ProfileSettings,
    profile: ProfileInfo,
    placeName: String,
    weatherState: WeatherUiState = WeatherUiState(),
    sunToday: SunTimes? = null,
    sunsetText: String = "",
    calendarLine: String = "",
    pixelShiftOffset: Pair<Int, Int> = 0 to 0,
    tvInputs: List<TvInputItem> = emptyList(),
    installedApps: List<AndroidAppEntry>,
    iconPrinter: HalftoneIconPrinter,
    movingTile: String?,
    previewPart: DayPart?,
    previewLate: Boolean,
    now: ZonedDateTime,
    sessionSeconds: Long,
    initialFocusToken: Int,
    focusTarget: HomeFocusTarget = HomeFocusTarget.DEFAULT,
    showFooterHint: Boolean = true,
    pauseAnimation: Boolean = false,
    onOpenApp: (String) -> Unit,
    onOpenInput: (TvInputItem) -> Unit = {},
    onStartMove: (String) -> Unit,
    onMoveStep: (String, Char) -> Unit,
    onEndMove: (String, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenWeather: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val isChristmas = palette.themeId == HalftoneThemes.CHRISTMAS.id
    val motionMode = HalftoneThemes.resolveEffectiveMotionMode(palette.themeId, MotionMode.byId(settings.motion))
    val iconStyle = IconStyle.byId(settings.icons)
    val show = settings.show

    val displayTime = remember(now, previewPart, sunToday) {
        if (previewPart == null) {
            now
        } else {
            val mins = DayPartCalculator.dayPartMiddle(previewPart, sun = sunToday)
            now.withHour(mins / 60).withMinute(mins % 60)
        }
    }

    val clock = ClockAndEdition.clockParts(displayTime.hour, displayTime.minute, settings.h24)
    val colonVisible = (now.second % 2) == 0
    val localDate = displayTime.toLocalDate()
    val doy = ClockAndEdition.dayOfYear(localDate)
    val word = ClockAndEdition.wordOfTheDay(doy)
    val formattedDate = displayTime.format(DATE_FORMATTER)

    val breakLimitSec = (settings.breakAfter.toLongOrNull() ?: 120L) * 60L
    val effectiveSessionSec = if (previewLate) (if (breakLimitSec > 0) breakLimitSec else 7200L) + 900L else sessionSeconds
    val isLongSession = SettingsLogic.isLongSession(effectiveSessionSec, settings.wind, breakLimitSec)

    val visibleApps = remember(settings.order, settings.hidden) {
        settings.order.filter { it !in settings.hidden }
    }

    val firstFocusRequester = remember { FocusRequester() }
    val settingsFocusRequester = remember { FocusRequester() }
    val profilesFocusRequester = remember { FocusRequester() }
    val weatherFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    val scrollScope = rememberCoroutineScope()
    val rootCoordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val cardLedgesMap = remember { LinkedHashMap<String, ElfLedge>() }
    var ledgeRevision by remember { mutableIntStateOf(0) }
    val elfEngine = remember { ChristmasElfEngine() }

    fun removeCardLedge(id: String) {
        if (cardLedgesMap.remove(id) != null) {
            ledgeRevision++
        }
    }

    fun recordCardLedge(id: String, coords: LayoutCoordinates) {
        if (!isChristmas) return
        val root = rootCoordsRef[0] ?: return
        if (!root.isAttached || !coords.isAttached) {
            removeCardLedge(id)
            return
        }
        val rootW = root.size.width.toFloat()
        val rootH = root.size.height.toFloat()
        if (rootW <= 0f || rootH <= 0f) return
        val scale = rootW / 1920f

        val pos = root.localPositionOf(coords, Offset.Zero)
        val w = coords.size.width.toFloat()
        val h = coords.size.height.toFloat()
        if (w <= 0f || h <= 0f) {
            removeCardLedge(id)
            return
        }

        // #58: Drop tiles scrolled outside the visible stage margins so elves never float in empty margins.
        val stageMargin = 48f * scale
        if (pos.x + w <= stageMargin || pos.x >= rootW - stageMargin || pos.y < 0f || pos.y > rootH) {
            removeCardLedge(id)
            return
        }

        val inset = minOf(24f * scale, w * 0.2f)
        // #58: Exclude a fixed on-screen horizontal band under the left-aligned "Recent apps" / "Apps" headings,
        // regardless of how far the LazyRow has scrolled.
        val isRowTile = id.startsWith("recent_") || id.startsWith("app_") || id == "settings_tile"
        val headingSafeMinX = if (isRowTile) 340f * scale else stageMargin
        val anchorLeft = pos.x + inset
        val left = maxOf(anchorLeft, headingSafeMinX, stageMargin)
        val right = minOf(pos.x + w - inset, rootW - stageMargin)
        if (right - left < 44f * scale) {
            removeCardLedge(id)
            return
        }
        val updated = ElfLedge(
            id = id,
            left = left,
            right = right,
            top = pos.y,
            anchorLeft = anchorLeft,
        )
        if (cardLedgesMap[id] != updated) {
            cardLedgesMap[id] = updated
            ledgeRevision++
        }
    }

    fun emitFocusSparkle(id: String) {
        if (!isChristmas || motionMode == MotionMode.STILL) return
        val ledge = cardLedgesMap[id] ?: return
        val width = (ledge.right - ledge.left).coerceAtLeast(40f)
        elfEngine.emitFocusSparkles(
            centerX = (ledge.left + ledge.right) * 0.5f,
            topY = ledge.top,
            width = width,
            goldColor = palette.c3,
            redColor = palette.c1,
        )
    }

    fun scrollToTopIfNeeded() {
        if (scrollState.value > 0) {
            scrollScope.launch {
                if (motionMode == MotionMode.STILL) {
                    scrollState.scrollTo(0)
                } else {
                    scrollState.animateScrollTo(0)
                }
            }
        }
    }

    LaunchedEffect(initialFocusToken) {
        val target = when (focusTarget) {
            HomeFocusTarget.SETTINGS -> settingsFocusRequester
            HomeFocusTarget.PROFILES -> profilesFocusRequester
            HomeFocusTarget.WEATHER -> weatherFocusRequester
            HomeFocusTarget.DEFAULT -> firstFocusRequester
        }
        if (focusTarget != HomeFocusTarget.SETTINGS && scrollState.value > 0) {
            scrollState.scrollTo(0)
        }
        if (runCatching { target.requestFocus() }.isFailure) {
            runCatching { firstFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoordsRef[0] = it },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = STAGE_HEIGHT.dp)
                    .graphicsLayer {
                        translationX = pixelShiftOffset.first.dp.toPx()
                        translationY = pixelShiftOffset.second.dp.toPx()
                    }
                    .padding(top = 28.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
        // 1. Morning edition header
        if (show[HomeSection.EDITION.key] != false) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBottomRule(palette.rule)
                    .padding(bottom = 10.dp)
                    .testTag("edition_header"),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(40.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isChristmas) {
                            HollyFlourishIcon(palette = palette)
                        }
                        Text(
                            text = "The Living Room",
                            fontFamily = HalftoneTypography.Literata,
                            fontStyle = FontStyle.Italic,
                            fontSize = 32.sp,
                            color = palette.ink,
                        )
                    }
                    Text(
                        text = "Edition No. $doy",
                        fontSize = 22.sp,
                        color = palette.soft,
                    )
                }

                Text(
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = palette.soft, fontSize = 22.sp)) {
                            append("Word of the day ")
                        }
                        withStyle(
                            SpanStyle(
                                color = palette.ink,
                                fontFamily = HalftoneTypography.Literata,
                                fontStyle = FontStyle.Italic,
                                fontSize = 26.sp,
                            ),
                        ) {
                            append(word.word)
                        }
                        withStyle(SpanStyle(color = palette.soft, fontSize = 22.sp)) {
                            append(", ${word.meaning}")
                        }
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (calendarLine.isNotEmpty() || sunsetText.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        if (calendarLine.isNotEmpty()) {
                            Text(
                                text = calendarLine,
                                fontSize = 22.sp,
                                color = palette.soft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("edition_calendar"),
                            )
                        }
                        if (sunsetText.isNotEmpty()) {
                            val sunLabel = if (sunsetText.startsWith("Sunrise ") || sunsetText.startsWith("Sunset ")) {
                                sunsetText
                            } else {
                                "Sunset $sunsetText"
                            }
                            Text(
                                text = sunLabel,
                                fontSize = 22.sp,
                                color = palette.soft,
                                maxLines = 1,
                                modifier = Modifier.testTag("edition_sunset"),
                            )
                        }
                    }
                }
            }
        }

        // 2. Hero row: clock/session/profile left, weather card right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (show[HomeSection.GREETING.key] != false) {
                    Text(
                        text = if (isChristmas) "Merry Christmas" else ClockAndEdition.greeting(displayTime.hour),
                        fontFamily = HalftoneTypography.Literata,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Light,
                        fontSize = 36.sp,
                        color = palette.soft,
                    )
                }

                if (show[HomeSection.CLOCK.key] != false) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val clockStyle = TextStyle(
                                fontFamily = HalftoneTypography.Literata,
                                fontWeight = FontWeight.Light,
                                fontSize = 168.sp,
                                lineHeight = 152.sp,
                                letterSpacing = (-3).sp,
                                fontFeatureSettings = "tnum, lnum",
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                            )
                            Text(text = clock.hours, style = clockStyle, color = palette.ink)
                            Text(
                                text = ":",
                                style = clockStyle,
                                color = palette.accent,
                                modifier = Modifier.alpha(if (colonVisible) 1f else 0.3f),
                            )
                            Text(text = clock.minutes, style = clockStyle, color = palette.ink)
                        }
                        if (clock.suffix.isNotEmpty()) {
                            Text(
                                text = clock.suffix,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Light,
                                color = palette.soft,
                                modifier = Modifier.padding(bottom = 14.dp),
                            )
                        }
                    }
                }

                if (show[HomeSection.DATE.key] != false) {
                    Text(
                        text = formattedDate,
                        fontFamily = HalftoneTypography.Literata,
                        fontSize = 40.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (show[HomeSection.SESSION.key] != false) {
                        val chipBg = if (isLongSession) {
                            Color(colorMix(palette.c1.toArgb(), palette.card.toArgb(), 0.30f))
                        } else {
                            palette.card
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(chipBg)
                                .border(2.dp, palette.rule, RoundedCornerShape(999.dp))
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                                .testTag("session_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            HalftoneVectorIcon(
                                key = "timer",
                                tint = palette.accent,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                text = if (isLongSession) "Time for a break?" else "Watching for",
                                fontSize = 26.sp,
                                color = palette.soft,
                            )
                            Text(
                                text = ClockAndEdition.formatDuration(effectiveSessionSec),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(fontFeatureSettings = "tnum, lnum"),
                                color = palette.ink,
                            )
                        }
                    }

                    val profileHi = profileInkColor(profile.ink, palette.isDark)
                    HalftoneFocusable(
                        onClick = onOpenProfiles,
                        accentColor = profileHi,
                        cornerRadius = 999.dp,
                        tinted = true,
                        motionMode = motionMode,
                        onFocusChanged = { if (it) scrollToTopIfNeeded() },
                        modifier = Modifier
                            .focusRequester(profilesFocusRequester)
                            .testTag("profile_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 24.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ProfileAvatarCircle(profile = profile, sizeDp = 46)
                            Text(
                                text = profile.name,
                                fontSize = 24.sp,
                                color = palette.ink,
                            )
                        }
                    }
                }
            }

            if (show[HomeSection.WEATHER.key] != false) {
                val isDay = WeatherModel.isLocationDay(displayTime, weatherState.cache?.data)
                WeatherCard(
                    placeName = placeName,
                    weatherState = weatherState,
                    unit = settings.unit,
                    h24 = settings.h24,
                    nowMs = now.toInstant().toEpochMilli(),
                    isDay = isDay,
                    showForecast = show[HomeSection.FORECAST.key] != false,
                    motionMode = motionMode,
                    focusRequester = weatherFocusRequester,
                    onFocused = { scrollToTopIfNeeded() },
                    onClick = onOpenWeather,
                )
            }
        }
        }

        // 3. Bottom rows: First row (Recent / Pinned) + Apps + clean Android TV remote hints
        val rowMode = RowMode.byId(settings.row)
        val firstRowApps = remember(settings) { SettingsLogic.rowApps(settings) }
        val firstRowHasFocusTarget = rowMode != RowMode.OFF && firstRowApps.isNotEmpty()
        val nowMs = now.toInstant().toEpochMilli()

        Column(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (rowMode != RowMode.OFF) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (rowMode == RowMode.PINNED) "Pinned" else "Recent apps",
                        fontSize = 26.sp,
                        color = palette.soft,
                        modifier = Modifier
                            .padding(horizontal = 104.dp)
                            .testTag("first_row_heading"),
                    )

                    if (firstRowApps.isEmpty()) {
                        Text(
                            text = if (rowMode == RowMode.PINNED) {
                                "Pin apps in Settings › First row."
                            } else {
                                "Apps you open from Halftone show up here."
                            },
                            fontSize = 26.sp,
                            color = palette.soft,
                            modifier = Modifier
                                .padding(horizontal = 104.dp, vertical = 8.dp)
                                .testTag("first_row_empty"),
                        )
                    } else {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            contentPadding = PaddingValues(start = 104.dp, end = 124.dp, top = 14.dp, bottom = 18.dp),
                        ) {
                            itemsIndexed(firstRowApps, key = { _, item -> item.name }) { idx, entry ->
                                val starterIdx = IconHalftone.STARTER_NAMES.indexOf(entry.name)
                                val baseIdx = (if (starterIdx >= 0) starterIdx else 0) + idx
                                val colorA = palette.processColor(baseIdx)
                                val colorB = palette.processColor(baseIdx + 2)
                                val colorK = palette.processColor(baseIdx + 3)
                                val hiColor = palette.processColor(baseIdx + 1)

                                val recentId = "recent_${entry.name}"
                                DisposableEffect(recentId) {
                                    onDispose { removeCardLedge(recentId) }
                                }
                                HalftoneFocusable(
                                    onClick = { onOpenApp(entry.name) },
                                    accentColor = hiColor,
                                    cornerRadius = 20.dp,
                                    tinted = true,
                                    motionMode = motionMode,
                                    onFocusChanged = {
                                        if (it) {
                                            scrollToTopIfNeeded()
                                            emitFocusSparkle(recentId)
                                        }
                                    },
                                    modifier = Modifier
                                        .width(316.dp)
                                        .onGloballyPositioned { recordCardLedge(recentId, it) }
                                        .then(
                                            if (firstRowHasFocusTarget && idx == 0) {
                                                Modifier.focusRequester(firstFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .testTag("first_row_${entry.name}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        PosterArtwork(
                                            name = entry.name,
                                            variant = baseIdx % 4,
                                            colorA = colorA,
                                            colorB = colorB,
                                            colorK = colorK,
                                            isChristmas = isChristmas,
                                        )
                                        Text(
                                            text = if (entry.t > 0L) {
                                                SettingsLogic.agoText(entry.t, nowMs)
                                            } else {
                                                "Pinned"
                                            },
                                            fontSize = 20.sp,
                                            color = palette.soft,
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (show[HomeSection.APPS.key] != false) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Apps",
                        fontSize = 26.sp,
                        color = palette.soft,
                        modifier = Modifier.padding(horizontal = 104.dp),
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        contentPadding = PaddingValues(start = 104.dp, end = 124.dp, top = 14.dp, bottom = 18.dp),
                    ) {
                        itemsIndexed(visibleApps, key = { _, name -> name }) { index, name ->
                            val starterIdx = IconHalftone.STARTER_NAMES.indexOf(name)
                            val colorIdx = if (starterIdx >= 0) starterIdx else index
                            val hiColor = palette.processColor(colorIdx)
                            val appEntry = installedApps.firstOrNull {
                                it.packageName == settings.added.firstOrNull { a -> a.name == name }?.id
                            } ?: resolveStarterEntry(name, installedApps)

                            val appLedgeId = "app_$name"
                            DisposableEffect(appLedgeId) {
                                onDispose { removeCardLedge(appLedgeId) }
                            }
                            AppTileButton(
                                name = name,
                                starterIconKey = IconHalftone.starterIconKey(name),
                                appEntry = appEntry,
                                iconStyle = iconStyle,
                                iconPrinter = iconPrinter,
                                accentColor = hiColor,
                                isMoving = movingTile == name,
                                motionMode = motionMode,
                                modifier = Modifier
                                    .onGloballyPositioned { recordCardLedge(appLedgeId, it) }
                                    .then(
                                        if (!firstRowHasFocusTarget && index == 0) {
                                            Modifier.focusRequester(firstFocusRequester)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("app_tile_$name"),
                                onOpen = { onOpenApp(name) },
                                onStartMove = { onStartMove(name) },
                                onMoveStep = { dir -> onMoveStep(name, dir) },
                                onEndMove = { hide -> onEndMove(name, hide) },
                                onFocusChanged = {
                                    if (it) {
                                        scrollToTopIfNeeded()
                                        emitFocusSparkle(appLedgeId)
                                    }
                                },
                            )
                        }

                        item(key = "__settings__") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                if (visibleApps.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(74.dp)
                                            .background(palette.rule),
                                    )
                                }
                                HalftoneFocusable(
                                    onClick = onOpenSettings,
                                    accentColor = palette.accent,
                                    cornerRadius = 22.dp,
                                    tinted = false,
                                    motionMode = motionMode,
                                    onFocusChanged = {
                                        if (it) {
                                            scrollToTopIfNeeded()
                                            emitFocusSparkle("settings_tile")
                                        }
                                    },
                                    modifier = Modifier
                                        .size(width = 184.dp, height = 114.dp)
                                        .onGloballyPositioned { recordCardLedge("settings_tile", it) }
                                        .focusRequester(settingsFocusRequester)
                                        .then(
                                            if (!firstRowHasFocusTarget && visibleApps.isEmpty()) {
                                                Modifier.focusRequester(firstFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .testTag("settings_tile"),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                    ) {
                                        HalftoneVectorIcon(
                                            key = "gear",
                                            tint = rememberTileIconColor(palette.accent),
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Text(
                                            text = "Home settings",
                                            fontSize = 20.sp,
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (show[HomeSection.INPUTS.key] != false && tvInputs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Inputs",
                        fontSize = 26.sp,
                        color = palette.soft,
                        modifier = Modifier
                            .padding(horizontal = 104.dp)
                            .testTag("inputs_heading"),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        contentPadding = PaddingValues(start = 104.dp, end = 124.dp, top = 14.dp, bottom = 18.dp),
                    ) {
                        itemsIndexed(tvInputs, key = { _, item -> item.id }) { index, item ->
                            val hiColor = palette.processColor(index + 2)
                            HalftoneFocusable(
                                onClick = { onOpenInput(item) },
                                accentColor = hiColor,
                                cornerRadius = 24.dp,
                                tinted = true,
                                motionMode = motionMode,
                                modifier = Modifier.testTag("input_tile_${item.key}"),
                            ) {
                                val focused = LocalHalftoneFocused.current
                                val iconTint = rememberTileIconColor(hiColor, focused)
                                Row(
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    HalftoneVectorIcon(
                                        key = "hdmi",
                                        tint = iconTint,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Text(
                                        text = item.label,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.ink,
                                    )
                                    if (item.detail.isNotEmpty()) {
                                        Text(
                                            text = item.detail,
                                            fontSize = 24.sp,
                                            color = palette.soft,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showFooterHint && show[HomeSection.HINTS.key] != false) {
                val hintText = when {
                    movingTile != null -> "Left / Right moves · Down hides · OK sets down"
                    settings.backStartsAmbient -> "Arrows move · OK opens · Hold OK moves or hides · Back for Ambient"
                    else -> "Arrows move · OK opens · Hold OK moves or hides"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("remote_hints"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = hintText,
                        fontSize = 20.sp,
                        color = palette.soft,
                    )
                }
            }
        }
        }
        }

        if (isChristmas) {
            ChristmasHomeEffectsOverlay(
                engine = elfEngine,
                ledgesProvider = { cardLedgesMap.values.toList() },
                motionMode = motionMode,
                pauseAnimation = pauseAnimation,
                ledgeRevisionProvider = { ledgeRevision },
            )
        }
    }
}

@Composable
private fun WeatherCard(
    placeName: String,
    weatherState: WeatherUiState,
    unit: String,
    h24: Boolean,
    nowMs: Long,
    isDay: Boolean = true,
    showForecast: Boolean,
    motionMode: MotionMode = MotionMode.CALM,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    onClick: () -> Unit = {},
) {
    val palette = LocalHalftonePalette.current
    val isChristmas = palette.themeId == HalftoneThemes.CHRISTMAS.id
    val data = weatherState.cache?.data
    val status = WeatherModel.weatherStatus(
        cache = weatherState.cache,
        failed = weatherState.failed,
        nowMs = nowMs,
        h24 = h24,
    )

    Box(modifier = Modifier.width(580.dp)) {
        HalftoneFocusable(
            onClick = onClick,
            cornerRadius = 28.dp,
            tinted = false,
            motionMode = motionMode,
            onFocusChanged = { if (it) onFocused() },
            contentAlignment = Alignment.TopStart,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .testTag("weather_card"),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = placeName,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
                color = palette.ink,
            )
            Text(
                text = status.text,
                fontSize = 20.sp,
                color = palette.soft,
                modifier = Modifier.testTag("weather_status"),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            if (data != null) {
                HalftoneVectorIcon(
                    key = HalftoneIcons.weatherIconKey(data.i, isDay),
                    tint = palette.c3,
                    modifier = Modifier.size(84.dp),
                )
            } else {
                Box(modifier = Modifier.size(84.dp))
            }
            Column {
                Text(
                    text = data?.let { ClockAndEdition.temperature(it.t.toDouble(), unit) } ?: "–",
                    fontFamily = HalftoneTypography.Literata,
                    fontSize = 78.sp,
                    lineHeight = 78.sp,
                    fontWeight = FontWeight.Light,
                    style = TextStyle(
                        fontFeatureSettings = "tnum, lnum",
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = palette.ink,
                )
                val cond = data?.c ?: if (status.state == WeatherStatusState.NONE) "No connection" else ""
                if (cond.isNotEmpty()) {
                    Text(
                        text = cond,
                        fontSize = 26.sp,
                        color = palette.soft,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        if (data != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                val hi = ClockAndEdition.temperature(data.hi.toDouble(), unit)
                val lo = ClockAndEdition.temperature(data.lo.toDouble(), unit)
                Text(text = "H $hi  L $lo", fontSize = 22.sp, color = palette.soft)
                Text(text = "Humidity ${data.h}%", fontSize = 22.sp, color = palette.soft)
                Text(
                    text = "Wind ${ClockAndEdition.windSpeed(data.w.toDouble(), unit)}",
                    fontSize = 22.sp,
                    color = palette.soft,
                )
            }
        } else {
            Text(
                text = "Weather by Open-Meteo",
                fontSize = 22.sp,
                color = palette.soft,
            )
        }

        val credit = if (data?.provider == "MET Norway") {
            "Weather data by MET Norway"
        } else {
            "Weather data by Open-Meteo.com"
        }
        Text(
            text = credit,
            fontSize = 16.sp,
            color = palette.soft,
        )

        if (showForecast) {
            HorizontalDivider(thickness = 1.5.dp, color = palette.line)
            if (data != null && data.d.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    data.d.take(5).forEach { day ->
                        val shortDay = runCatching {
                            LocalDate.parse(day.date).dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
                        }.getOrDefault(day.date)
                        val hi = ClockAndEdition.temperature(day.hi.toDouble(), unit)
                        val lo = ClockAndEdition.temperature(day.lo.toDouble(), unit)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(text = shortDay, fontSize = 20.sp, color = palette.soft)
                            HalftoneVectorIcon(
                                key = day.icon,
                                tint = palette.ink,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = palette.ink)) { append("$hi ") }
                                    withStyle(SpanStyle(color = palette.soft)) { append(lo) }
                                },
                                fontSize = 20.sp,
                                style = TextStyle(fontFeatureSettings = "tnum, lnum"),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        }
        }

        if (isChristmas) {
            WeatherSnowdriftTrim(
                palette = palette,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-24).dp, y = (-5).dp),
            )
        }
    }
}

@Composable
private fun AppTileButton(
    name: String,
    starterIconKey: String?,
    appEntry: AndroidAppEntry?,
    iconStyle: IconStyle,
    iconPrinter: HalftoneIconPrinter,
    accentColor: Color,
    isMoving: Boolean,
    motionMode: MotionMode,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onStartMove: () -> Unit,
    onMoveStep: (Char) -> Unit,
    onEndMove: (Boolean) -> Unit,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val palette = LocalHalftonePalette.current

    HalftoneFocusable(
        onClick = {
            if (isMoving) onEndMove(false) else onOpen()
        },
        onLongClick = {
            if (!isMoving) onStartMove()
        },
        onFocusChanged = onFocusChanged,
        onKeyEvent = { ev ->
            if (ev.type == KeyEventType.KeyDown) {
                if (isMoving) {
                    when (ev.key) {
                        Key.DirectionLeft -> {
                            onMoveStep('l')
                            true
                        }
                        Key.DirectionRight -> {
                            onMoveStep('r')
                            true
                        }
                        Key.DirectionDown -> {
                            onEndMove(true)
                            true
                        }
                        Key.Back, Key.Escape, Key.M -> {
                            if (ev.nativeKeyEvent.repeatCount == 0) {
                                onEndMove(false)
                            }
                            true
                        }
                        else -> false
                    }
                } else if (ev.key == Key.M && ev.nativeKeyEvent.repeatCount == 0) {
                    onStartMove()
                    true
                } else {
                    false
                }
            } else {
                false
            }
        },
        accentColor = accentColor,
        cornerRadius = 22.dp,
        tinted = true,
        isMoving = isMoving,
        motionMode = motionMode,
        modifier = modifier.size(width = 156.dp, height = 114.dp),
    ) {
        val focused = LocalHalftoneFocused.current
        val iconTint = rememberTileIconColor(accentColor, focused)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            AppTileIcon(
                name = name,
                starterIconKey = starterIconKey,
                appEntry = appEntry,
                iconStyle = iconStyle,
                iconPrinter = iconPrinter,
                iconTint = iconTint,
            )
            val displayLabel = if (
                name.equals("Settings", ignoreCase = true) &&
                (appEntry?.packageName == "com.android.tv.settings" || appEntry?.packageName == "com.android.settings")
            ) {
                "TV settings"
            } else {
                name
            }
            Text(
                text = displayLabel,
                fontSize = 22.sp,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 136.dp),
            )
        }
    }
}

@Composable
private fun AppTileIcon(
    name: String,
    starterIconKey: String?,
    appEntry: AndroidAppEntry?,
    iconStyle: IconStyle,
    iconPrinter: HalftoneIconPrinter,
    iconTint: Color,
) {
    val palette = LocalHalftonePalette.current
    val drawable = appEntry?.iconDrawable

    when (iconStyle) {
        IconStyle.LETTER -> {
            Box(modifier = Modifier.height(42.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = IconHalftone.appInitials(name),
                    fontFamily = HalftoneTypography.Literata,
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    color = iconTint,
                )
            }
        }
        IconStyle.ORIGINAL -> {
            if (drawable != null) {
                val pkg = appEntry.packageName
                val bmp = remember(pkg, drawable) {
                    iconPrinter.getOriginalIcon(pkg, drawable)
                }
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else if (starterIconKey != null) {
                HalftoneVectorIcon(key = starterIconKey, tint = iconTint, modifier = Modifier.size(42.dp))
            } else {
                Box(modifier = Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = IconHalftone.appInitials(name),
                        fontFamily = HalftoneTypography.Literata,
                        fontSize = 38.sp,
                        color = palette.ink,
                    )
                }
            }
        }
        IconStyle.PRINTED -> {
            if (drawable != null) {
                val pkg = appEntry.packageName
                val inkArgb = iconTint.toArgb()
                val bmp = remember(pkg, drawable, inkArgb) {
                    iconPrinter.getPrintedIcon(pkg, drawable, inkArgb)
                }
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp),
                )
            } else if (starterIconKey != null) {
                HalftoneVectorIcon(key = starterIconKey, tint = iconTint, modifier = Modifier.size(42.dp))
            } else {
                Box(modifier = Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = IconHalftone.appInitials(name),
                        fontFamily = HalftoneTypography.Literata,
                        fontSize = 38.sp,
                        color = iconTint,
                    )
                }
            }
        }
    }
}

/**
 * #65: Stable matte-print profile hues that keep each profile's chosen colour recognizable
 * across all themes (Christmas, Riso, Newsprint, E-Ink, Night paper, etc.), adjusting only
 * lightness slightly on dark themes for crisp contrast.
 */
fun profileInkColor(ink: Int, isDark: Boolean): Color {
    val lightPalette = listOf(
        Color(0xFFC85A4B), // 0: Terracotta Red
        Color(0xFF3E7A5C), // 1: Pine Green
        Color(0xFFD4A03E), // 2: Warm Gold
        Color(0xFF4E74A6), // 3: Slate Blue
        Color(0xFF856099), // 4: Plum Purple
    )
    val darkPalette = listOf(
        Color(0xFFD97A6C), // 0: Terracotta Red
        Color(0xFF5EA380), // 1: Pine Green
        Color(0xFFE3B861), // 2: Warm Gold
        Color(0xFF7397C7), // 3: Slate Blue
        Color(0xFFA582B8), // 4: Plum Purple
    )
    val list = if (isDark) darkPalette else lightPalette
    val idx = ((ink % list.size) + list.size) % list.size
    return list[idx]
}

@Composable
fun ProfileAvatarCircle(
    profile: ProfileInfo,
    sizeDp: Int,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val hi = profileInkColor(profile.ink, palette.isDark)
    val bg = Color(colorMix(hi.toArgb(), palette.paper.toArgb(), 0.56f))

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg)
            .border(2.dp, palette.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val iconKey = profile.avatar.takeIf { it != "letter" }
        if (iconKey != null) {
            HalftoneVectorIcon(
                key = iconKey,
                tint = palette.ink,
                modifier = Modifier.size((sizeDp * 0.5f).dp),
            )
        } else {
            Text(
                text = (profile.name.firstOrNull() ?: '?').uppercaseChar().toString(),
                fontFamily = HalftoneTypography.Literata,
                fontSize = (sizeDp * 0.48f).sp,
                color = palette.ink,
            )
        }
    }
}

private fun resolveStarterEntry(
    tileName: String,
    installedApps: List<AndroidAppEntry>,
): AndroidAppEntry? {
    val pkg = IconHalftone.findInstalledApp(tileName, installedApps.map { it.toCoreInfo() }) ?: return null
    return installedApps.firstOrNull { it.packageName == pkg }
}

private fun Modifier.drawBottomRule(color: Color): Modifier = drawBehind {
    val stroke = 2.dp.toPx()
    drawLine(
        color = color,
        start = Offset(0f, size.height - stroke / 2f),
        end = Offset(size.width, size.height - stroke / 2f),
        strokeWidth = stroke,
    )
}

@Composable
private fun PosterArtwork(
    name: String,
    variant: Int,
    colorA: Color,
    colorB: Color,
    colorK: Color,
    isChristmas: Boolean = false,
) {
    val palette = LocalHalftonePalette.current
    val bg = Color(colorMix(colorA.toArgb(), palette.paper.toArgb(), 0.30f))
    val dotPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isChristmas) {
                when (variant % 4) {
                    0 -> {
                        // Wrapped Christmas gift box with golden bow
                        val bx = size.width - 120.dp.toPx()
                        val by = 24.dp.toPx()
                        val bw = 96.dp.toPx()
                        val bh = 74.dp.toPx()
                        drawRoundRect(
                            color = colorB.copy(alpha = 0.88f),
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(8.dp.toPx()),
                        )
                        drawRect(palette.paper.copy(alpha = 0.92f), Offset(bx + bw * 0.44f, by), Size(12.dp.toPx(), bh))
                        drawRect(palette.paper.copy(alpha = 0.92f), Offset(bx, by + bh * 0.42f), Size(bw, 12.dp.toPx()))
                        val bow = Path().apply {
                            val cx = bx + bw * 0.5f
                            moveTo(cx, by)
                            cubicTo(cx - 14.dp.toPx(), by - 18.dp.toPx(), cx - 30.dp.toPx(), by - 8.dp.toPx(), cx - 14.dp.toPx(), by)
                            moveTo(cx, by)
                            cubicTo(cx + 14.dp.toPx(), by - 18.dp.toPx(), cx + 30.dp.toPx(), by - 8.dp.toPx(), cx + 14.dp.toPx(), by)
                        }
                        drawPath(bow, color = palette.c3, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                        drawCircle(palette.c3.copy(alpha = 0.72f), 3.5.dp.toPx(), Offset(52.dp.toPx(), 28.dp.toPx()))
                        drawCircle(colorB.copy(alpha = 0.6f), 2.5.dp.toPx(), Offset(114.dp.toPx(), 42.dp.toPx()))
                    }
                    1 -> {
                        // Decorated winter pine with golden star & baubles
                        val cx = size.width - 80.dp.toPx()
                        val tree1 = Path().apply {
                            moveTo(cx, 18.dp.toPx())
                            lineTo(cx - 33.dp.toPx(), 88.dp.toPx())
                            lineTo(cx + 33.dp.toPx(), 88.dp.toPx())
                            close()
                        }
                        val tree2 = Path().apply {
                            moveTo(cx + 40.dp.toPx(), 34.dp.toPx())
                            lineTo(cx + 14.dp.toPx(), 92.dp.toPx())
                            lineTo(cx + 66.dp.toPx(), 92.dp.toPx())
                            close()
                        }
                        drawPath(tree1, palette.c2.copy(alpha = 0.88f))
                        drawPath(tree2, palette.c4.copy(alpha = 0.75f))
                        drawCircle(palette.c3, 6.dp.toPx(), Offset(cx, 15.dp.toPx()))
                        drawCircle(palette.c1, 4.dp.toPx(), Offset(cx - 9.dp.toPx(), 52.dp.toPx()))
                        drawCircle(palette.c3, 4.dp.toPx(), Offset(cx + 8.dp.toPx(), 64.dp.toPx()))
                        drawCircle(palette.c3, 3.5.dp.toPx(), Offset(cx - 12.dp.toPx(), 74.dp.toPx()))
                        drawRect(palette.paper.copy(alpha = 0.58f), Offset(0f, 88.dp.toPx()), Size(size.width, 24.dp.toPx()))
                    }
                    2 -> {
                        // Hanging ornament & pine wreath
                        val ox = size.width - 104.dp.toPx()
                        drawLine(palette.ink.copy(alpha = 0.45f), Offset(ox, 0f), Offset(ox, 30.dp.toPx()), strokeWidth = 1.8.dp.toPx())
                        drawCircle(palette.c1.copy(alpha = 0.88f), 22.dp.toPx(), Offset(ox, 52.dp.toPx()))
                        val band = Path().apply {
                            moveTo(ox - 18.dp.toPx(), 52.dp.toPx())
                            quadraticTo(ox, 42.dp.toPx(), ox + 18.dp.toPx(), 52.dp.toPx())
                        }
                        drawPath(band, palette.c3, style = Stroke(3.dp.toPx()))
                        val wx = size.width - 46.dp.toPx()
                        drawCircle(palette.c2.copy(alpha = 0.85f), 24.dp.toPx(), Offset(wx, 54.dp.toPx()), style = Stroke(9.dp.toPx()))
                        drawCircle(palette.c1, 4.5.dp.toPx(), Offset(wx, 30.dp.toPx()))
                        drawCircle(palette.c3, 3.dp.toPx(), Offset(wx + 18.dp.toPx(), 46.dp.toPx()))
                        drawCircle(palette.c1, 3.dp.toPx(), Offset(wx - 16.dp.toPx(), 64.dp.toPx()))
                    }
                    else -> {
                        // Festive candy-cane & holly diagonal stripes
                        rotate(degrees = -18f, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) {
                            drawRect(palette.c1.copy(alpha = 0.82f), Offset(-50.dp.toPx(), 24.dp.toPx()), Size(480.dp.toPx(), 28.dp.toPx()))
                            drawRect(palette.c2.copy(alpha = 0.82f), Offset(-40.dp.toPx(), 64.dp.toPx()), Size(480.dp.toPx(), 28.dp.toPx()))
                            drawRect(palette.c3.copy(alpha = 0.78f), Offset(-20.dp.toPx(), 102.dp.toPx()), Size(480.dp.toPx(), 18.dp.toPx()))
                        }
                    }
                }
            } else {
                when (variant % 4) {
                    0 -> {
                        // Circle top-right + bottom ink band
                        drawCircle(
                            color = colorB,
                            radius = 64.dp.toPx(),
                            center = Offset(size.width - 34.dp.toPx() - 64.dp.toPx(), 12.dp.toPx() + 64.dp.toPx()),
                        )
                        drawRect(
                            color = colorK,
                            topLeft = Offset(0f, size.height - 56.dp.toPx()),
                            size = Size(size.width, 56.dp.toPx()),
                        )
                    }
                    1 -> {
                        // Two diagonal -18 deg stripes
                        rotate(degrees = -18f, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) {
                            drawRect(
                                color = colorB,
                                topLeft = Offset(-50.dp.toPx(), 26.dp.toPx()),
                                size = Size(480.dp.toPx(), 66.dp.toPx()),
                            )
                            drawRect(
                                color = colorK,
                                topLeft = Offset(-20.dp.toPx(), 102.dp.toPx()),
                                size = Size(480.dp.toPx(), 46.dp.toPx()),
                            )
                        }
                    }
                    2 -> {
                        // Two overlapping large circles
                        drawCircle(
                            color = colorB,
                            radius = 112.dp.toPx(),
                            center = Offset((-52f + 112f).dp.toPx(), (44f + 112f).dp.toPx()),
                        )
                        drawCircle(
                            color = colorK,
                            radius = 68.dp.toPx(),
                            center = Offset((186f + 68f).dp.toPx(), (-36f + 68f).dp.toPx()),
                        )
                    }
                    else -> {
                        // Three staggered circles
                        drawCircle(
                            color = colorB,
                            radius = 42.dp.toPx(),
                            center = Offset((32f + 42f).dp.toPx(), (16f + 42f).dp.toPx()),
                        )
                        drawCircle(
                            color = colorK,
                            radius = 42.dp.toPx(),
                            center = Offset((116f + 42f).dp.toPx(), (52f + 42f).dp.toPx()),
                        )
                        drawCircle(
                            color = colorB,
                            radius = 42.dp.toPx(),
                            center = Offset((200f + 42f).dp.toPx(), (16f + 42f).dp.toPx()),
                        )
                    }
                }
            }

            // Newsprint halftone dot screen over poster shapes (cached BitmapShader)
            dotPaint.shader = HalftoneDotShaderCache.dotMatrixShader(
                stepPx = 6.dp.toPx(),
                dotRadiusPx = 1.4.dp.toPx(),
                colorArgb = bg.copy(alpha = 0.55f).toArgb(),
            )
            drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, dotPaint)
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.paper)
                .padding(horizontal = 12.dp, vertical = 3.dp),
        ) {
            Text(
                text = name,
                fontFamily = HalftoneTypography.Literata,
                fontWeight = FontWeight.Medium,
                fontSize = 24.sp,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
