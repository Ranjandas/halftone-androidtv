package io.github.ranjandas.halftone.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.CalendarLogic
import io.github.ranjandas.halftone.core.ClockAndEdition
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.DayPartCalculator
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternResolver
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.Place
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.data.AppRepository
import io.github.ranjandas.halftone.data.CalendarRepository
import io.github.ranjandas.halftone.data.DeviceInfoProvider
import io.github.ranjandas.halftone.data.SettingsRepository
import io.github.ranjandas.halftone.data.WeatherRepository
import io.github.ranjandas.halftone.ui.home.HomeScreen
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.overlays.CalendarLinkOverlay
import io.github.ranjandas.halftone.ui.overlays.PlacePickerOverlay
import io.github.ranjandas.halftone.ui.settings.SettingsOverlay
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import io.github.ranjandas.halftone.ui.theme.rememberAnimatedHalftonePalette
import io.github.ranjandas.halftone.ui.wallpaper.EInkFlashOverlay
import io.github.ranjandas.halftone.ui.wallpaper.HalftoneWallpaper
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class ActiveLayer {
    HOME,
    SETTINGS,
    PLACE,
    CALENDAR,
}

@Composable
fun HalftoneApp(
    settingsRepository: SettingsRepository,
    appRepository: AppRepository,
    weatherRepository: WeatherRepository? = null,
    calendarRepository: CalendarRepository? = null,
    rendererOverride: WallpaperRendererKind? = null,
) {
    val context = LocalContext.current
    val resolvedWeatherRepo = remember(weatherRepository, context) {
        weatherRepository ?: WeatherRepository(context)
    }
    val resolvedCalendarRepo = remember(calendarRepository, context) {
        calendarRepository ?: CalendarRepository(context)
    }

    val store by settingsRepository.storeFlow.collectAsState(initial = HalftoneStore())
    val installedApps by appRepository.installedApps.collectAsState()
    val weatherState by resolvedWeatherRepo.state.collectAsState()
    val calendarState by resolvedCalendarRepo.state.collectAsState()
    val scope = rememberCoroutineScope()
    val iconPrinter = remember { HalftoneIconPrinter() }

    val activePlace = store.place ?: SettingsLogic.DEFAULT_PLACE
    val calendarUrl = store.calendar

    DisposableEffect(appRepository) {
        appRepository.startWatching()
        onDispose { appRepository.stopWatching() }
    }

    DisposableEffect(resolvedWeatherRepo, resolvedCalendarRepo, activePlace, calendarUrl) {
        val unregister = resolvedWeatherRepo.registerConnectivityCallback(context) {
            scope.launch {
                resolvedWeatherRepo.refreshIfNeeded(activePlace, force = true)
                resolvedCalendarRepo.refreshIfNeeded(calendarUrl, force = true)
            }
        }
        onDispose { unregister() }
    }

    LaunchedEffect(activePlace) {
        resolvedWeatherRepo.loadCached(activePlace)
        while (true) {
            resolvedWeatherRepo.refreshIfNeeded(activePlace, force = false)
            delay(60_000L)
        }
    }

    LaunchedEffect(calendarUrl) {
        resolvedCalendarRepo.loadCached(calendarUrl)
        while (true) {
            resolvedCalendarRepo.refreshIfNeeded(calendarUrl, force = false)
            delay(60_000L)
        }
    }

    val initialApps = remember(installedApps) {
        appRepository.computeInitialApps(installedApps)
    }
    val settings = remember(store, initialApps) {
        SettingsRepository.effectiveSettings(store, initialApps.order, initialApps.added)
    }
    val activeProfile = remember(store) {
        store.profiles.firstOrNull { it.id == store.cur } ?: store.profiles.first()
    }

    var activeLayer by remember { mutableStateOf(ActiveLayer.HOME) }
    var movingTile by remember { mutableStateOf<String?>(null) }
    var previewPart by remember { mutableStateOf<DayPart?>(null) }
    var previewLate by remember { mutableStateOf(false) }
    var flashNonce by remember { mutableIntStateOf(0) }
    var homeFocusToken by remember { mutableIntStateOf(0) }
    var aboutInfo by remember { mutableStateOf(DeviceInfoProvider.collect(context)) }

    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var sessionStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastMinute by remember { mutableIntStateOf(now.minute) }

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastJob by remember { mutableStateOf<Job?>(null) }

    fun showToast(message: String, durationMs: Long = 1800L) {
        toastJob?.cancel()
        toastMessage = message
        toastJob = scope.launch {
            delay(durationMs)
            toastMessage = null
        }
    }

    LaunchedEffect(activeLayer) {
        if (activeLayer == ActiveLayer.SETTINGS) {
            aboutInfo = DeviceInfoProvider.collect(context)
        }
    }

    LaunchedEffect(settings.motion) {
        while (true) {
            val current = ZonedDateTime.now()
            val tMs = System.currentTimeMillis()
            sessionStartMs = SettingsLogic.sessionStart(sessionStartMs, lastTickMs, tMs)
            lastTickMs = tMs
            now = current
            if (current.minute != lastMinute) {
                lastMinute = current.minute
                if (MotionMode.byId(settings.motion) == MotionMode.EINK) {
                    flashNonce++
                }
            }
            delay(1000L)
        }
    }

    val wx = weatherState.cache?.data
    val todayIso = now.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
    val sunToday = DayPartCalculator.sunTimes(wx?.days, wx?.sunrise, wx?.sunset, todayIso)
    val sunsetIso = wx?.let { f ->
        val i = f.days.indexOf(todayIso)
        if (i >= 0) f.sunset.getOrNull(i) else f.sunset.firstOrNull()
    }
    val sunsetText = sunsetIso?.let { ClockAndEdition.formatLocalTime(it, settings.h24) }.orEmpty()

    val previewMins = previewPart?.let { DayPartCalculator.dayPartMiddle(it, sun = sunToday) }
    val displayHour = previewMins?.div(60) ?: now.hour
    val displayMinute = previewMins?.rem(60) ?: now.minute
    val displayNow = if (previewPart == null) now else now.withHour(displayHour).withMinute(displayMinute)
    val calendarLine = CalendarLogic.calendarLine(calendarState.cache?.events, displayNow, settings.h24)

    val resolvedThemeId = DayPartCalculator.resolveThemeId(
        choice = settings.theme,
        hour = displayHour,
        minute = displayMinute,
        sun = sunToday,
        themes = settings.dayThemes,
    )
    var lastShownThemeId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(resolvedThemeId, settings.theme, activeLayer) {
        if (lastShownThemeId != null &&
            lastShownThemeId != resolvedThemeId &&
            settings.theme == "auto" &&
            activeLayer == ActiveLayer.HOME
        ) {
            flashNonce++
        }
        lastShownThemeId = resolvedThemeId
    }
    val theme = HalftoneThemes.get(resolvedThemeId)
    val palette = rememberAnimatedHalftonePalette(theme)

    val chosenPattern = WallpaperPattern.byId(settings.pattern)
    val resolvedPattern = PatternResolver.resolvePattern(
        choice = chosenPattern,
        weatherIcon = wx?.i ?: "pc",
        baseRotationDeg = chosenPattern.defaultRotationDeg,
        isDay = wx?.isDay ?: true,
    )
    val motionMode = MotionMode.byId(settings.motion)
    val patternSize = PatternSize.byId(settings.psize)
    val warmTint = SettingsLogic.isQuietHour(
        hour = displayHour,
        enabled = settings.wind,
        fromHour = settings.quietFrom.toIntOrNull() ?: 22,
        toHour = settings.quietTo.toIntOrNull() ?: 5,
    )

    val weatherLookKey = if (wx != null && chosenPattern == WallpaperPattern.WEATHER) {
        "${resolvedPattern.pattern.id}|${resolvedPattern.rotationDeg}|${resolvedPattern.fall.id}"
    } else {
        null
    }
    var weatherFadeNonce by remember { mutableIntStateOf(0) }
    var lastWeatherLook by remember { mutableStateOf<String?>(null) }
    var lastWeatherPatternChoice by remember { mutableStateOf(chosenPattern) }
    LaunchedEffect(weatherLookKey, chosenPattern) {
        if (chosenPattern != WallpaperPattern.WEATHER) {
            lastWeatherLook = null
        } else if (weatherLookKey != null) {
            if (lastWeatherPatternChoice == WallpaperPattern.WEATHER &&
                lastWeatherLook != null &&
                lastWeatherLook != weatherLookKey
            ) {
                weatherFadeNonce++
            }
            lastWeatherLook = weatherLookKey
        }
        lastWeatherPatternChoice = chosenPattern
    }

    val wallpaperState = WallpaperState(
        theme = theme,
        resolvedPattern = resolvedPattern,
        patternSize = patternSize,
        motionMode = motionMode,
        warmNightTint = warmTint,
    )

    val sessionSeconds = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)

    TvStageLayout(
        palette = palette,
        modifier = Modifier.onPreviewKeyEvent { ev ->
            if (ev.type != KeyEventType.KeyDown || ev.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent false
            when (ev.key) {
                Key.Menu, Key.Settings, Key.S -> {
                    if (activeLayer == ActiveLayer.SETTINGS) {
                        activeLayer = ActiveLayer.HOME
                        homeFocusToken++
                    } else {
                        movingTile = null
                        activeLayer = ActiveLayer.SETTINGS
                    }
                    true
                }
                Key.Back, Key.Escape -> {
                    when {
                        movingTile != null -> {
                            movingTile = null
                            true
                        }
                        activeLayer == ActiveLayer.PLACE || activeLayer == ActiveLayer.CALENDAR -> {
                            activeLayer = ActiveLayer.SETTINGS
                            true
                        }
                        activeLayer != ActiveLayer.HOME -> {
                            activeLayer = ActiveLayer.HOME
                            homeFocusToken++
                            true
                        }
                        else -> false
                    }
                }
                else -> false
            }
        },
    ) {
        HalftoneWallpaper(
            state = wallpaperState,
            weatherFadeNonce = weatherFadeNonce,
            rendererOverride = rendererOverride,
        )

        HomeScreen(
            settings = settings,
            profile = activeProfile,
            placeName = activePlace.name,
            weatherState = weatherState,
            sunToday = sunToday,
            sunsetText = sunsetText,
            calendarLine = calendarLine,
            installedApps = installedApps,
            iconPrinter = iconPrinter,
            movingTile = movingTile,
            previewPart = previewPart,
            previewLate = previewLate,
            now = now,
            sessionSeconds = sessionSeconds,
            initialFocusToken = homeFocusToken,
            onOpenApp = { name ->
                val target = appRepository.resolveAppEntry(name, settings.added, installedApps)
                if (target == null) {
                    showToast("$name isn't installed on this TV")
                } else {
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added) { s ->
                            s.copy(recent = SettingsLogic.recordRecent(s.recent, name))
                        }
                    }
                    if (appRepository.launchApp(target.packageName)) {
                        showToast("Opening $name…")
                    } else {
                        showToast("Couldn't open $name")
                    }
                }
            },
            onStartMove = { name ->
                movingTile = name
                showToast("Left and right to move · Down to hide · OK to drop", 2600L)
            },
            onMoveStep = { name, dir ->
                scope.launch {
                    settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added) { s ->
                        s.copy(order = SettingsLogic.moveTile(s.order, s.hidden, name, dir))
                    }
                }
            },
            onEndMove = { name, hide ->
                movingTile = null
                if (hide) {
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added) { s ->
                            if (name in s.hidden) s else s.copy(hidden = s.hidden + name)
                        }
                    }
                    showToast("$name hidden. Bring it back in Settings")
                }
            },
            onOpenSettings = {
                movingTile = null
                activeLayer = ActiveLayer.SETTINGS
            },
            onOpenProfiles = {
                showToast("Profile switcher arrives in Milestone 3")
            },
        )

        if (activeLayer == ActiveLayer.SETTINGS) {
            SettingsOverlay(
                store = store,
                profile = activeProfile,
                settings = settings,
                aboutInfo = aboutInfo,
                sunToday = sunToday,
                liveForecast = wx,
                previewPart = previewPart,
                previewLate = previewLate,
                onUpdateSettings = { transform ->
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(
                            initialApps.order,
                            initialApps.added,
                            transform,
                        )
                    }
                },
                onResetProfile = {
                    scope.launch { settingsRepository.resetCurrentProfile() }
                },
                onPreviewPartChange = { previewPart = it },
                onPreviewLateChange = { previewLate = it },
                onOpenPlacePicker = { activeLayer = ActiveLayer.PLACE },
                onOpenCalendarLink = { activeLayer = ActiveLayer.CALENDAR },
                onOpenHomeSettings = {
                    if (!DeviceInfoProvider.openHomeSettings(context)) {
                        showToast("Couldn't open Home app settings")
                    }
                },
                onOpenDeviceSettings = {
                    if (!DeviceInfoProvider.openDeviceSettings(context)) {
                        showToast("Couldn't open Android TV settings")
                    }
                },
                onFlash = { flashNonce++ },
                onToast = { msg -> showToast(msg) },
                onClose = {
                    activeLayer = ActiveLayer.HOME
                    homeFocusToken++
                },
            )
        }

        if (activeLayer == ActiveLayer.PLACE) {
            PlacePickerOverlay(
                currentPlaceName = activePlace.name,
                motionMode = motionMode,
                onSearch = { q -> resolvedWeatherRepo.searchPlaces(q) },
                onDetect = { resolvedWeatherRepo.detectPlace() },
                onPickPlace = { picked ->
                    val nextPlace = Place(name = picked.name, lat = picked.lat, lon = picked.lon)
                    scope.launch {
                        settingsRepository.updateStore { it.copy(place = nextPlace) }
                        resolvedWeatherRepo.clearForPlaceChange(nextPlace)
                        resolvedWeatherRepo.refreshIfNeeded(nextPlace, force = true)
                    }
                    showToast("Weather for ${picked.name}")
                    activeLayer = ActiveLayer.SETTINGS
                },
                onClose = { activeLayer = ActiveLayer.SETTINGS },
            )
        }

        if (activeLayer == ActiveLayer.CALENDAR) {
            CalendarLinkOverlay(
                currentUrl = store.calendar,
                motionMode = motionMode,
                onSave = { url ->
                    val nextUrl = url.ifBlank { null }
                    scope.launch {
                        resolvedCalendarRepo.clearCache()
                        settingsRepository.updateStore { it.copy(calendar = nextUrl) }
                        if (nextUrl != null) {
                            resolvedCalendarRepo.refreshIfNeeded(nextUrl, force = true)
                        }
                    }
                    if (nextUrl != null) {
                        showToast("Calendar line saved")
                    }
                    activeLayer = ActiveLayer.SETTINGS
                },
                onRemove = {
                    scope.launch {
                        resolvedCalendarRepo.clearCache()
                        settingsRepository.updateStore { it.copy(calendar = null) }
                    }
                    showToast("Calendar line removed")
                    activeLayer = ActiveLayer.SETTINGS
                },
                onClose = { activeLayer = ActiveLayer.SETTINGS },
            )
        }

        EInkFlashOverlay(
            flashNonce = flashNonce,
            motionMode = motionMode,
        )

        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 110.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.paper)
                    .border(2.dp, palette.rule, RoundedCornerShape(999.dp))
                    .padding(horizontal = 40.dp, vertical = 20.dp)
                    .testTag("toast_pill"),
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    fontSize = 30.sp,
                    color = palette.ink,
                )
            }
        }
    }
}
