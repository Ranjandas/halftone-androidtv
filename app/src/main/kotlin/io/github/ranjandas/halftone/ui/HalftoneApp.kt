package io.github.ranjandas.halftone.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberUpdatedState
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
import io.github.ranjandas.halftone.core.AddedApp
import io.github.ranjandas.halftone.core.BACKUP_FILE
import io.github.ranjandas.halftone.core.CalendarLogic
import io.github.ranjandas.halftone.core.ClockAndEdition
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.DayPartCalculator
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.IconHalftone
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternResolver
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.Place
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.core.WeatherModel
import io.github.ranjandas.halftone.data.AppRepository
import io.github.ranjandas.halftone.data.BackupRepository
import io.github.ranjandas.halftone.data.CalendarRepository
import io.github.ranjandas.halftone.data.DeviceInfoProvider
import io.github.ranjandas.halftone.data.LanBackupServer
import io.github.ranjandas.halftone.data.SettingsRepository
import io.github.ranjandas.halftone.data.TvInputRepository
import io.github.ranjandas.halftone.data.WatchSessionTracker
import io.github.ranjandas.halftone.data.WeatherRepository
import androidx.compose.foundation.rememberScrollState
import io.github.ranjandas.halftone.home.HomeTakeoverPreferences
import io.github.ranjandas.halftone.ui.home.HomeFocusTarget
import io.github.ranjandas.halftone.ui.home.HomeScreen
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.overlays.AddAppsOverlay
import io.github.ranjandas.halftone.ui.overlays.AmbientOverlay
import io.github.ranjandas.halftone.ui.overlays.BackupCompanionOverlay
import io.github.ranjandas.halftone.ui.overlays.CalendarLinkOverlay
import io.github.ranjandas.halftone.ui.overlays.PinPadOverlay
import io.github.ranjandas.halftone.ui.overlays.PinnedAppsOverlay
import io.github.ranjandas.halftone.ui.overlays.PlacePickerOverlay
import io.github.ranjandas.halftone.ui.overlays.TextPromptOverlay
import io.github.ranjandas.halftone.ui.overlays.WhoOverlay
import io.github.ranjandas.halftone.ui.settings.SettingsOverlay
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import io.github.ranjandas.halftone.ui.theme.rememberAnimatedHalftonePalette
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.ranjandas.halftone.ui.wallpaper.EInkFlashOverlay
import io.github.ranjandas.halftone.ui.wallpaper.HalftoneWallpaper
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class ActiveLayer {
    HOME,
    SETTINGS,
    PLACE,
    CALENDAR,
    WHO,
    PIN,
    TEXT_PROMPT,
    ADD_APP,
    PINNED_APPS,
    AMBIENT,
    BACKUP_QR,
}

private data class PinPromptState(
    val sessionKey: Any,
    val title: String,
    val expectedPin: String?,
    val wrongMessage: String = "Wrong PIN. Try again.",
    val returnLayer: ActiveLayer,
    val onAccepted: (String) -> Unit,
)

private data class TextPromptState(
    val title: String,
    val initialValue: String,
    val placeholder: String = "Name",
    val maxLength: Int = 16,
    val onSubmit: (String) -> String?,
)

@Composable
fun HalftoneApp(
    settingsRepository: SettingsRepository,
    appRepository: AppRepository,
    weatherRepository: WeatherRepository? = null,
    calendarRepository: CalendarRepository? = null,
    tvInputRepository: TvInputRepository? = null,
    backupRepository: BackupRepository? = null,
    rendererOverride: WallpaperRendererKind? = null,
) {
    val context = LocalContext.current
    val resolvedWeatherRepo = remember(weatherRepository, context) {
        weatherRepository ?: WeatherRepository(context)
    }
    val resolvedCalendarRepo = remember(calendarRepository, context) {
        calendarRepository ?: CalendarRepository(context)
    }
    val resolvedTvInputRepo = remember(tvInputRepository, context) {
        tvInputRepository ?: TvInputRepository(context)
    }
    val resolvedBackupRepo = remember(backupRepository, context) {
        backupRepository ?: BackupRepository(context)
    }

    val loadedStore by settingsRepository.storeFlow.collectAsState(initial = null as HalftoneStore?)
    val store = loadedStore ?: HalftoneStore()
    val currentStoreState by rememberUpdatedState(store)
    val installedApps by appRepository.installedApps.collectAsState()
    val tvInputs by resolvedTvInputRepo.inputs.collectAsState()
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

    DisposableEffect(resolvedTvInputRepo) {
        resolvedTvInputRepo.startWatching()
        onDispose { resolvedTvInputRepo.stopWatching() }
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
            delay(resolvedWeatherRepo.nextRetryDelayMs())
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
    val allInstalledLabels = remember(installedApps) {
        installedApps.map { it.label }.distinct()
    }
    val settings = remember(store, initialApps, allInstalledLabels) {
        SettingsRepository.effectiveSettings(
            store = store,
            defaultOrder = initialApps.order,
            defaultAdded = initialApps.added,
            allInstalledApps = allInstalledLabels,
        )
    }
    val activeProfile = remember(store) {
        store.profiles.firstOrNull { it.id == store.cur } ?: store.profiles.first()
    }

    var activeLayer by remember { mutableStateOf(ActiveLayer.HOME) }
    var didInitialGate by remember { mutableStateOf(false) }
    LaunchedEffect(loadedStore != null) {
        val initial = loadedStore
        if (initial != null && !didInitialGate) {
            didInitialGate = true
            if (initial.ask) {
                activeLayer = ActiveLayer.WHO
            }
        }
    }

    var pinPrompt by remember { mutableStateOf<PinPromptState?>(null) }
    var textPrompt by remember { mutableStateOf<TextPromptState?>(null) }
    var textPromptMessage by remember { mutableStateOf<String?>(null) }
    var lanSessionUrl by remember { mutableStateOf<String?>(null) }
    var lanSessionStatus by remember { mutableStateOf<String?>(null) }
    var lanSessionError by remember { mutableStateOf<String?>(null) }
    var promptSeq by remember { mutableIntStateOf(0) }
    var movingTile by remember { mutableStateOf<String?>(null) }
    var previewPart by remember { mutableStateOf<DayPart?>(null) }
    var previewLate by remember { mutableStateOf(false) }
    var flashNonce by remember { mutableIntStateOf(0) }
    var homeFocusToken by remember { mutableIntStateOf(0) }
    var homeFocusTarget by remember { mutableStateOf(HomeFocusTarget.DEFAULT) }
    var placeOpenedFromHome by remember { mutableStateOf(false) }
    var settingsReturnTag by remember { mutableStateOf<String?>(null) }
    val settingsScrollState = rememberScrollState()
    var aboutInfo by remember { mutableStateOf(DeviceInfoProvider.collect(context)) }
    var homeOverrideEnabled by remember { mutableStateOf(HomeTakeoverPreferences.isOverrideEnabled(context)) }

    // #56: "Try it out" previews only apply while Settings is open and never carry over to Home or other profiles.
    LaunchedEffect(activeLayer, store.cur) {
        if (activeLayer != ActiveLayer.SETTINGS) {
            previewPart = null
            previewLate = false
        }
    }

    val watchSessionTracker = remember(context) { WatchSessionTracker(context) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var sessionStartElapsedMs by remember(watchSessionTracker) {
        mutableLongStateOf(watchSessionTracker.syncAndGetStartElapsedMs())
    }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastMinute by remember { mutableIntStateOf(now.minute) }
    var ambientNudge by remember { mutableStateOf(SettingsLogic.ambientNudge()) }
    var shiftStep by remember { mutableIntStateOf(0) }
    val pixelShiftOffset = if (settings.shift) SettingsLogic.pixelShift(shiftStep) else 0 to 0

    DisposableEffect(watchSessionTracker) {
        val unregister = watchSessionTracker.registerScreenReceiver { updatedStart ->
            sessionStartElapsedMs = updatedStart
        }
        onDispose { unregister() }
    }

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

    suspend fun applyImportedStore(next: HalftoneStore) {
        val nextPlace = next.place ?: SettingsLogic.DEFAULT_PLACE
        settingsRepository.updateStore { next }
        resolvedWeatherRepo.clearForPlaceChange(nextPlace)
        resolvedCalendarRepo.clearCache()
        withContext(Dispatchers.Main) {
            flashNonce++
            textPrompt = null
            textPromptMessage = null
            activeLayer = ActiveLayer.SETTINGS
            val count = next.profiles.size
            showToast("Settings loaded: $count profile${if (count == 1) "" else "s"}", 2600L)
        }
        scope.launch {
            resolvedWeatherRepo.refreshIfNeeded(nextPlace, force = true)
            if (!next.calendar.isNullOrBlank()) {
                resolvedCalendarRepo.refreshIfNeeded(next.calendar, force = true)
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    resolvedBackupRepo.writeToUri(uri, currentStoreState)
                }
                res.fold(
                    onSuccess = { showToast("Saved $BACKUP_FILE", 2600L) },
                    onFailure = { showToast("Couldn't save backup file", 2600L) },
                )
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    resolvedBackupRepo.readFromUri(uri)
                }
                res.fold(
                    onSuccess = { loaded -> applyImportedStore(loaded) },
                    onFailure = { err -> showToast(err.message ?: "Couldn't read backup file", 3000L) },
                )
            }
        }
    }

    DisposableEffect(activeLayer == ActiveLayer.BACKUP_QR) {
        if (activeLayer != ActiveLayer.BACKUP_QR) {
            return@DisposableEffect onDispose {}
        }
        val server = LanBackupServer()
        val started = server.start(
            exportProvider = {
                resolvedBackupRepo.exportJson(currentStoreState)
            },
            onImportJson = { rawJson ->
                val parsed = resolvedBackupRepo.parseBackup(rawJson).getOrElse { err ->
                    return@start Result.failure(err)
                }
                runBlocking {
                    applyImportedStore(parsed)
                }
                Result.success(parsed.profiles.size)
            },
        )
        started.fold(
            onSuccess = { info ->
                lanSessionUrl = info.url
                lanSessionStatus = null
                lanSessionError = null
            },
            onFailure = { err ->
                lanSessionUrl = null
                lanSessionStatus = null
                lanSessionError = err.message ?: "Connect this TV to Wi-Fi or Ethernet first"
            },
        )
        onDispose {
            server.stop()
            lanSessionUrl = null
            lanSessionStatus = null
            lanSessionError = null
        }
    }

    LaunchedEffect(activeLayer) {
        if (activeLayer == ActiveLayer.SETTINGS) {
            aboutInfo = DeviceInfoProvider.collect(context)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPlace by rememberUpdatedState(activePlace)
    val currentCalendarUrl by rememberUpdatedState(calendarUrl)
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lastInteractionMs = System.currentTimeMillis()
                sessionStartElapsedMs = watchSessionTracker.syncAndGetStartElapsedMs()
                aboutInfo = DeviceInfoProvider.collect(context)
                homeOverrideEnabled = HomeTakeoverPreferences.isOverrideEnabled(context)
                scope.launch {
                    resolvedWeatherRepo.refreshIfNeeded(
                        currentPlace,
                        force = resolvedWeatherRepo.state.value.failed,
                    )
                    resolvedCalendarRepo.refreshIfNeeded(currentCalendarUrl, force = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(settings.shift) {
        if (!settings.shift) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(3L * 60_000L)
            shiftStep++
        }
    }

    LaunchedEffect(settings.motion, settings.ambient, activeLayer, movingTile) {
        while (true) {
            val current = ZonedDateTime.now()
            val tMs = System.currentTimeMillis()
            now = current
            if (current.minute != lastMinute) {
                lastMinute = current.minute
                if (MotionMode.byId(settings.motion) != MotionMode.STILL &&
                    (MotionMode.byId(settings.motion) == MotionMode.EINK || activeLayer == ActiveLayer.AMBIENT)
                ) {
                    flashNonce++
                }
                if (activeLayer == ActiveLayer.AMBIENT) {
                    ambientNudge = SettingsLogic.ambientNudge()
                }
            }
            val idleMins = settings.ambient.toLongOrNull()
            if (activeLayer == ActiveLayer.HOME &&
                movingTile == null &&
                idleMins != null &&
                idleMins > 0L &&
                tMs - lastInteractionMs >= idleMins * 60_000L
            ) {
                movingTile = null
                ambientNudge = SettingsLogic.ambientNudge()
                flashNonce++
                activeLayer = ActiveLayer.AMBIENT
            }
            delay(1000L)
        }
    }

    val wx = weatherState.cache?.data
    val weatherNow = WeatherModel.locationNow(now, wx)
    val todayIso = weatherNow.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
    val sunToday = DayPartCalculator.sunTimes(wx?.days, wx?.sunrise, wx?.sunset, todayIso)
    val previewMins = previewPart?.let { DayPartCalculator.dayPartMiddle(it, sun = sunToday) }
    val displayHour = previewMins?.div(60) ?: now.hour
    val displayMinute = previewMins?.rem(60) ?: now.minute
    val displayNow = if (previewPart == null) now else now.withHour(displayHour).withMinute(displayMinute)
    val displayMins = displayHour * 60 + displayMinute
    val weatherMins = previewMins ?: (weatherNow.hour * 60 + weatherNow.minute)
    val calendarLine = CalendarLogic.calendarLine(calendarState.cache?.events, displayNow, settings.h24)

    // #61 & #94: After sunset (or before dawn) in the weather location's timezone, show next Sunrise.
    val sunsetText = wx?.let { f ->
        val idx = f.days.indexOf(todayIso).takeIf { it >= 0 } ?: 0
        val isAfterSunset = sunToday != null && weatherMins >= sunToday.setMinutes
        val isBeforeSunrise = sunToday != null && weatherMins < sunToday.riseMinutes
        if (isAfterSunset || isBeforeSunrise) {
            val nextSunriseIso = if (isAfterSunset) {
                f.sunrise.getOrNull(idx + 1) ?: f.sunrise.getOrNull(idx)
            } else {
                f.sunrise.getOrNull(idx)
            }
            nextSunriseIso?.let { "Sunrise ${ClockAndEdition.formatLocalTime(it, settings.h24)}" }
        } else {
            f.sunset.getOrNull(idx)?.let { "Sunset ${ClockAndEdition.formatLocalTime(it, settings.h24)}" }
        }
    }.orEmpty()

    val effectiveThemeChoice = if (store.seasonalForAll) HalftoneThemes.CHRISTMAS.id else settings.theme
    val resolvedThemeId = DayPartCalculator.resolveThemeId(
        choice = effectiveThemeChoice,
        hour = displayHour,
        minute = displayMinute,
        sun = sunToday,
        themes = settings.dayThemes,
    )
    var lastShownThemeId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(resolvedThemeId, effectiveThemeChoice, activeLayer) {
        if (lastShownThemeId != null &&
            lastShownThemeId != resolvedThemeId &&
            effectiveThemeChoice == "auto" &&
            activeLayer == ActiveLayer.HOME
        ) {
            flashNonce++
        }
        lastShownThemeId = resolvedThemeId
    }
    val currentDayPart = previewPart ?: DayPartCalculator.dayPartAt(displayMins, sunToday)
    val theme = if (resolvedThemeId == HalftoneThemes.CHRISTMAS.id && currentDayPart == DayPart.NIGHT) {
        HalftoneThemes.CHRISTMAS_NIGHT
    } else {
        HalftoneThemes.get(resolvedThemeId)
    }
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

    val sessionSeconds = watchSessionTracker.elapsedSeconds(sessionStartElapsedMs)

    fun requestOpenSettings() {
        movingTile = null
        if (SettingsLogic.needsPin(activeProfile, null, store.pin)) {
            val expectedPin = store.pin
            pinPrompt = PinPromptState(
                sessionKey = ++promptSeq,
                title = "PIN to open settings",
                expectedPin = expectedPin,
                returnLayer = ActiveLayer.HOME,
                onAccepted = {
                    pinPrompt = null
                    activeLayer = ActiveLayer.SETTINGS
                },
            )
            activeLayer = ActiveLayer.PIN
        } else {
            activeLayer = ActiveLayer.SETTINGS
        }
    }

    fun requestSwitchProfile(target: ProfileInfo) {
        fun commitSwitch() {
            scope.launch {
                settingsRepository.updateStore { it.copy(cur = target.id) }
            }
            flashNonce++
            activeLayer = ActiveLayer.HOME
            homeFocusToken++
            showToast("Hi, ${target.name}")
        }
        if (SettingsLogic.needsPin(activeProfile, target, store.pin)) {
            val expectedPin = store.pin
            pinPrompt = PinPromptState(
                sessionKey = ++promptSeq,
                title = "PIN to leave ${activeProfile.name}",
                expectedPin = expectedPin,
                returnLayer = ActiveLayer.WHO,
                onAccepted = {
                    pinPrompt = null
                    commitSwitch()
                },
            )
            activeLayer = ActiveLayer.PIN
        } else {
            commitSwitch()
        }
    }

    fun enterAmbient() {
        movingTile = null
        ambientNudge = SettingsLogic.ambientNudge()
        flashNonce++
        activeLayer = ActiveLayer.AMBIENT
    }

    fun exitAmbient() {
        val nowTs = System.currentTimeMillis()
        sessionStartElapsedMs = watchSessionTracker.reset()
        lastInteractionMs = nowTs
        activeLayer = ActiveLayer.HOME
        homeFocusToken++
    }

    var navPauseUntilMs by remember { mutableLongStateOf(0L) }
    var pauseBackgroundAnimation by remember { mutableStateOf(false) }
    LaunchedEffect(navPauseUntilMs) {
        if (navPauseUntilMs <= 0L) return@LaunchedEffect
        pauseBackgroundAnimation = true
        val remaining = (navPauseUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
        if (remaining > 0L) delay(remaining)
        pauseBackgroundAnimation = false
    }

    fun handleBackAction(): Boolean = when {
        activeLayer == ActiveLayer.AMBIENT -> {
            exitAmbient()
            true
        }
        movingTile != null -> {
            movingTile = null
            true
        }
        activeLayer == ActiveLayer.PIN -> {
            val backTo = pinPrompt?.returnLayer ?: ActiveLayer.HOME
            pinPrompt = null
            activeLayer = backTo
            if (backTo == ActiveLayer.HOME) homeFocusToken++
            true
        }
        activeLayer == ActiveLayer.TEXT_PROMPT -> {
            textPrompt = null
            textPromptMessage = null
            activeLayer = ActiveLayer.SETTINGS
            true
        }
        activeLayer == ActiveLayer.PLACE -> {
            if (placeOpenedFromHome) {
                placeOpenedFromHome = false
                activeLayer = ActiveLayer.HOME
                homeFocusToken++
            } else {
                activeLayer = ActiveLayer.SETTINGS
            }
            true
        }
        activeLayer == ActiveLayer.CALENDAR ||
            activeLayer == ActiveLayer.ADD_APP ||
            activeLayer == ActiveLayer.PINNED_APPS ||
            activeLayer == ActiveLayer.BACKUP_QR -> {
            activeLayer = ActiveLayer.SETTINGS
            true
        }
        activeLayer != ActiveLayer.HOME -> {
            activeLayer = ActiveLayer.HOME
            homeFocusToken++
            true
        }
        settings.backStartsAmbient -> {
            enterAmbient()
            true
        }
        else -> {
            // #113: A Home launcher must never finish() on Back from Home, otherwise
            // the stock launcher flashes through and Accessibility relaunches MainActivity.
            true
        }
    }

    BackHandler(enabled = true) {
        lastInteractionMs = System.currentTimeMillis()
        handleBackAction()
    }

    TvStageLayout(
        palette = palette,
        modifier = Modifier.onPreviewKeyEvent { ev ->
            if (ev.type == KeyEventType.KeyDown && (
                    ev.key == Key.DirectionLeft ||
                        ev.key == Key.DirectionRight ||
                        ev.key == Key.DirectionUp ||
                        ev.key == Key.DirectionDown
                    )
            ) {
                // #90: Freeze background wallpaper & elf ticks while focus animation + row scroll settle.
                navPauseUntilMs = System.currentTimeMillis() + 400L
            }
            if (ev.type != KeyEventType.KeyDown || ev.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent false
            lastInteractionMs = System.currentTimeMillis()
            if (activeLayer == ActiveLayer.AMBIENT) {
                return@onPreviewKeyEvent when (ev.key) {
                    Key.VolumeUp, Key.VolumeDown, Key.VolumeMute -> false
                    else -> {
                        exitAmbient()
                        true
                    }
                }
            }
            when (ev.key) {
                Key.Menu, Key.Settings, Key.S -> {
                    val isTypingOverlay = activeLayer == ActiveLayer.PLACE ||
                        activeLayer == ActiveLayer.CALENDAR ||
                        activeLayer == ActiveLayer.TEXT_PROMPT
                    if (ev.key == Key.S && isTypingOverlay) {
                        false
                    } else if (activeLayer == ActiveLayer.SETTINGS) {
                        activeLayer = ActiveLayer.HOME
                        homeFocusToken++
                        true
                    } else {
                        requestOpenSettings()
                        true
                    }
                }
                Key.Back, Key.Escape -> handleBackAction()
                else -> false
            }
        },
    ) {
        HalftoneWallpaper(
            state = wallpaperState,
            weatherFadeNonce = weatherFadeNonce,
            pauseAnimation = pauseBackgroundAnimation,
            rendererOverride = rendererOverride,
        )

        if (activeLayer != ActiveLayer.AMBIENT) {
            HomeScreen(
                settings = settings,
                profile = activeProfile,
                placeName = activePlace.name,
                weatherState = weatherState,
                sunToday = sunToday,
                sunsetText = sunsetText,
                calendarLine = calendarLine,
                pixelShiftOffset = pixelShiftOffset,
                tvInputs = tvInputs,
                installedApps = installedApps,
            iconPrinter = iconPrinter,
            movingTile = movingTile,
            previewPart = previewPart,
            previewLate = previewLate,
            now = now,
            sessionSeconds = sessionSeconds,
            initialFocusToken = homeFocusToken,
            focusTarget = homeFocusTarget,
            showFooterHint = activeLayer == ActiveLayer.HOME,
            pauseAnimation = pauseBackgroundAnimation,
            onOpenApp = { name ->
                val target = appRepository.resolveAppEntry(name, settings.added, installedApps)
                if (target == null) {
                    showToast("$name isn't installed on this TV")
                } else {
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added, allInstalledLabels) { s ->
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
            onOpenInput = { item ->
                if (resolvedTvInputRepo.switchToInput(item)) {
                    showToast("Switching to ${item.label}…")
                } else {
                    showToast("Couldn't switch to ${item.label}")
                }
            },
            onStartMove = { name ->
                movingTile = name
                showToast("Left and right to move · Down to hide · OK to drop", 2600L)
            },
            onMoveStep = { name, dir ->
                scope.launch {
                    settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added, allInstalledLabels) { s ->
                        s.copy(order = SettingsLogic.moveTile(s.order, s.hidden, name, dir))
                    }
                }
            },
            onEndMove = { name, hide ->
                movingTile = null
                if (hide) {
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added, allInstalledLabels) { s ->
                            if (name in s.hidden) s else s.copy(hidden = s.hidden + name)
                        }
                    }
                    showToast("$name hidden. Bring it back in Settings")
                }
            },
            onOpenSettings = {
                homeFocusTarget = HomeFocusTarget.SETTINGS
                settingsReturnTag = null
                requestOpenSettings()
            },
            onOpenProfiles = {
                movingTile = null
                homeFocusTarget = HomeFocusTarget.PROFILES
                activeLayer = ActiveLayer.WHO
            },
            onOpenWeather = {
                movingTile = null
                homeFocusTarget = HomeFocusTarget.WEATHER
                placeOpenedFromHome = true
                activeLayer = ActiveLayer.PLACE
            },
        )
        }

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
                            allInstalledLabels,
                            transform,
                        )
                    }
                },
                onUpdateStore = { transform ->
                    scope.launch { settingsRepository.updateStore(transform) }
                },
                onResetProfile = {
                    scope.launch { settingsRepository.resetCurrentProfile() }
                },
                onPreviewPartChange = { previewPart = it },
                onPreviewLateChange = { previewLate = it },
                onOpenPlacePicker = {
                    placeOpenedFromHome = false
                    settingsReturnTag = "open_place_picker"
                    activeLayer = ActiveLayer.PLACE
                },
                onOpenCalendarLink = {
                    settingsReturnTag = "open_calendar_link"
                    activeLayer = ActiveLayer.CALENDAR
                },
                onOpenWho = {
                    settingsReturnTag = "open_who_from_settings"
                    activeLayer = ActiveLayer.WHO
                },
                onOpenPinnedApps = {
                    settingsReturnTag = "open_pinned_apps"
                    activeLayer = ActiveLayer.PINNED_APPS
                },
                onOpenAddApps = {
                    settingsReturnTag = "open_add_apps"
                    activeLayer = ActiveLayer.ADD_APP
                },
                onOpenDreamSettings = {
                    if (!DeviceInfoProvider.openDreamSettings(context)) {
                        showToast("Couldn't open screensaver settings")
                    }
                },
                onStartAmbient = { enterAmbient() },
                onRenameProfile = { target ->
                    textPrompt = TextPromptState(
                        title = "Rename profile",
                        initialValue = target.name,
                        maxLength = 16,
                    ) { raw ->
                        val cleaned = SettingsLogic.cleanName(raw)
                        if (cleaned.isEmpty()) {
                            "Type a name first."
                        } else {
                            scope.launch {
                                settingsRepository.updateStore { s ->
                                    s.copy(
                                        profiles = s.profiles.map {
                                            if (it.id == target.id) it.copy(name = cleaned) else it
                                        },
                                    )
                                }
                            }
                            textPrompt = null
                            activeLayer = ActiveLayer.SETTINGS
                            null
                        }
                    }
                    activeLayer = ActiveLayer.TEXT_PROMPT
                },
                onAddProfile = {
                    textPrompt = TextPromptState(
                        title = "New profile",
                        initialValue = "",
                        maxLength = 16,
                    ) { raw ->
                        val cleaned = SettingsLogic.cleanName(raw)
                        if (cleaned.isEmpty()) {
                            "Type a name first."
                        } else {
                            scope.launch {
                                settingsRepository.updateStore { s ->
                                    if (s.profiles.size >= io.github.ranjandas.halftone.core.MAX_PROFILES) {
                                        s
                                    } else {
                                        val added = ProfileInfo(
                                            id = SettingsLogic.newProfileId(s.profiles),
                                            name = cleaned,
                                            ink = s.profiles.size % 5,
                                        )
                                        s.copy(profiles = s.profiles + added)
                                    }
                                }
                            }
                            textPrompt = null
                            activeLayer = ActiveLayer.SETTINGS
                            null
                        }
                    }
                    activeLayer = ActiveLayer.TEXT_PROMPT
                },
                onConfigurePin = {
                    pinPrompt = PinPromptState(
                        sessionKey = ++promptSeq,
                        title = "Choose a 4-digit PIN",
                        expectedPin = null,
                        returnLayer = ActiveLayer.SETTINGS,
                        onAccepted = { firstPin ->
                            pinPrompt = PinPromptState(
                                sessionKey = ++promptSeq,
                                title = "Enter it again",
                                expectedPin = firstPin,
                                wrongMessage = "That didn't match. Try again.",
                                returnLayer = ActiveLayer.SETTINGS,
                                onAccepted = { confirmed ->
                                    scope.launch {
                                        settingsRepository.updateStore { it.copy(pin = confirmed) }
                                    }
                                    pinPrompt = null
                                    activeLayer = ActiveLayer.SETTINGS
                                    showToast("Kids PIN set")
                                },
                            )
                        },
                    )
                    activeLayer = ActiveLayer.PIN
                },
                onRemovePin = {
                    scope.launch {
                        settingsRepository.updateStore { it.copy(pin = null) }
                    }
                    showToast("Kids PIN removed")
                },
                onRemoveProfile = { target ->
                    scope.launch {
                        settingsRepository.updateStore { s ->
                            s.copy(
                                profiles = s.profiles.filterNot { it.id == target.id },
                                data = s.data - target.id,
                            )
                        }
                    }
                    showToast("${target.name} removed")
                },
                onOpenBackupQr = { activeLayer = ActiveLayer.BACKUP_QR },
                onBackupSaveFile = {
                    val launched = runCatching { createBackupLauncher.launch(BACKUP_FILE) }.isSuccess
                    if (!launched) {
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                resolvedBackupRepo.saveToFallbackFile(currentStoreState)
                            }
                            res.fold(
                                onSuccess = { file -> showToast("Saved ${file.name} to app folder", 2600L) },
                                onFailure = { showToast("Couldn't save backup file", 2600L) },
                            )
                        }
                    }
                },
                onBackupLoadFile = {
                    val launched = runCatching {
                        openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }.isSuccess
                    if (!launched) {
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                resolvedBackupRepo.loadFromFallbackFile()
                            }
                            res.fold(
                                onSuccess = { loaded -> applyImportedStore(loaded) },
                                onFailure = { err -> showToast(err.message ?: "Couldn't read backup file", 3000L) },
                            )
                        }
                    }
                },
                onBackupLoadLink = {
                    textPromptMessage = null
                    textPrompt = TextPromptState(
                        title = "Load from a web link",
                        initialValue = "",
                        placeholder = "https://…/halftone-settings.json",
                        maxLength = 512,
                    ) { raw ->
                        val url = resolvedBackupRepo.normalizeBackupUrl(raw)
                        if (url.isEmpty()) {
                            "That doesn't look like a web link."
                        } else {
                            textPromptMessage = "Loading…"
                            scope.launch {
                                val res = resolvedBackupRepo.fetchFromLink(url)
                                res.fold(
                                    onSuccess = { loaded -> applyImportedStore(loaded) },
                                    onFailure = { err ->
                                        textPromptMessage = err.message ?: "Couldn't download that link."
                                    },
                                )
                            }
                            null
                        }
                    }
                    activeLayer = ActiveLayer.TEXT_PROMPT
                },
                homeOverrideEnabled = homeOverrideEnabled,
                onToggleHomeOverride = { enabled ->
                    HomeTakeoverPreferences.setOverrideEnabled(context, enabled)
                    homeOverrideEnabled = enabled
                    showToast(
                        if (enabled) "Home button override enabled" else "Home button override paused",
                    )
                },
                onOpenAccessibilitySettings = {
                    if (!DeviceInfoProvider.openAccessibilitySettings(context)) {
                        showToast("Couldn't open Accessibility settings")
                    }
                },
                onOpenStockLauncher = {
                    if (!DeviceInfoProvider.openStockLauncher(context)) {
                        showToast("No other TV launcher found")
                    }
                },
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
                    settingsReturnTag = null
                    activeLayer = ActiveLayer.HOME
                    homeFocusToken++
                },
                scrollState = settingsScrollState,
                restoreFocusTag = settingsReturnTag,
                onFocusRestored = { settingsReturnTag = null },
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
                    if (placeOpenedFromHome) {
                        placeOpenedFromHome = false
                        activeLayer = ActiveLayer.HOME
                        homeFocusToken++
                    } else {
                        activeLayer = ActiveLayer.SETTINGS
                    }
                },
                onClose = {
                    if (placeOpenedFromHome) {
                        placeOpenedFromHome = false
                        activeLayer = ActiveLayer.HOME
                        homeFocusToken++
                    } else {
                        activeLayer = ActiveLayer.SETTINGS
                    }
                },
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

        if (activeLayer == ActiveLayer.WHO) {
            WhoOverlay(
                profiles = store.profiles,
                currentProfileId = store.cur,
                motionMode = motionMode,
                onSelectProfile = { chosen -> requestSwitchProfile(chosen) },
            )
        }

        val currentPinPrompt = pinPrompt
        if (activeLayer == ActiveLayer.PIN && currentPinPrompt != null) {
            PinPadOverlay(
                sessionKey = currentPinPrompt.sessionKey,
                title = currentPinPrompt.title,
                expectedPin = currentPinPrompt.expectedPin,
                wrongMessage = currentPinPrompt.wrongMessage,
                motionMode = motionMode,
                onAccepted = currentPinPrompt.onAccepted,
                onCancel = {
                    val backTo = currentPinPrompt.returnLayer
                    pinPrompt = null
                    activeLayer = backTo
                    if (backTo == ActiveLayer.HOME) homeFocusToken++
                },
            )
        }

        val currentTextPrompt = textPrompt
        if (activeLayer == ActiveLayer.TEXT_PROMPT && currentTextPrompt != null) {
            TextPromptOverlay(
                title = currentTextPrompt.title,
                initialValue = currentTextPrompt.initialValue,
                placeholder = currentTextPrompt.placeholder,
                maxLength = currentTextPrompt.maxLength,
                externalMessage = textPromptMessage,
                onTextChanged = { textPromptMessage = null },
                motionMode = motionMode,
                onSubmit = currentTextPrompt.onSubmit,
                onCancel = {
                    textPrompt = null
                    textPromptMessage = null
                    activeLayer = ActiveLayer.SETTINGS
                },
            )
        }

        if (activeLayer == ActiveLayer.BACKUP_QR) {
            BackupCompanionOverlay(
                sessionUrl = lanSessionUrl,
                statusMessage = lanSessionStatus,
                errorMessage = lanSessionError,
                motionMode = motionMode,
                onClose = { activeLayer = ActiveLayer.SETTINGS },
            )
        }

        if (activeLayer == ActiveLayer.ADD_APP) {
            val addablePackages = remember(installedApps, settings.order, settings.added) {
                IconHalftone.addableApps(
                    catalog = installedApps.map { it.toCoreInfo() },
                    onRow = settings.order,
                    resolvePackageForName = { name ->
                        appRepository.resolveAppEntry(name, settings.added, installedApps)?.packageName
                    },
                ).map { it.packageName }.toSet()
            }
            val addableEntries = remember(installedApps, addablePackages) {
                installedApps.filter { it.packageName in addablePackages }
            }
            AddAppsOverlay(
                addableApps = addableEntries,
                iconPrinter = iconPrinter,
                motionMode = motionMode,
                onAddApp = { app ->
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added, allInstalledLabels) { s ->
                            if (app.label in s.order) {
                                s
                            } else {
                                s.copy(
                                    added = SettingsLogic.cleanAdded(
                                        s.added + AddedApp(id = app.packageName, name = app.label),
                                        initialApps.order,
                                    ),
                                    order = s.order + app.label,
                                )
                            }
                        }
                    }
                    showToast("${app.label} added to your apps")
                },
                onClose = { activeLayer = ActiveLayer.SETTINGS },
            )
        }

        if (activeLayer == ActiveLayer.PINNED_APPS) {
            val visibleNames = remember(settings.order, settings.hidden) {
                settings.order.filter { it !in settings.hidden }
            }
            PinnedAppsOverlay(
                visibleAppNames = visibleNames,
                pinnedNames = settings.pinned,
                motionMode = motionMode,
                onTogglePin = { name ->
                    scope.launch {
                        settingsRepository.updateCurrentProfileSettings(initialApps.order, initialApps.added, allInstalledLabels) { s ->
                            val nextPinned = if (name in s.pinned) s.pinned - name else s.pinned + name
                            s.copy(pinned = nextPinned)
                        }
                    }
                },
                onClose = { activeLayer = ActiveLayer.SETTINGS },
            )
        }

        if (activeLayer == ActiveLayer.AMBIENT) {
            AmbientOverlay(
                now = displayNow,
                h24 = settings.h24,
                unit = settings.unit,
                placeName = activePlace.name,
                forecast = wx,
                showWeather = settings.show[io.github.ranjandas.halftone.core.HomeSection.WEATHER.key] != false,
                nudgeDp = ambientNudge,
                isQuietHours = SettingsLogic.isQuietHour(
                    hour = displayNow.hour,
                    enabled = settings.wind,
                    fromHour = settings.quietFrom.toIntOrNull() ?: 22,
                    toHour = settings.quietTo.toIntOrNull() ?: 5,
                ),
                showHint = true,
                onAnyInteraction = { exitAmbient() },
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
