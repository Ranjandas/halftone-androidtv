package io.github.ranjandas.halftone.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.DayPartCalculator
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternResolver
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.data.AppRepository
import io.github.ranjandas.halftone.data.SettingsRepository
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.home.HomeScreen
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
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

enum class ActiveLayer {
    HOME,
    SETTINGS,
}

@Composable
fun HalftoneApp(
    settingsRepository: SettingsRepository,
    appRepository: AppRepository,
    rendererOverride: WallpaperRendererKind? = null,
    settingsOverlayContent: @Composable (
        store: HalftoneStore,
        settings: ProfileSettings,
        previewPart: DayPart?,
        previewLate: Boolean,
        onPreviewPartChange: (DayPart?) -> Unit,
        onPreviewLateChange: (Boolean) -> Unit,
        onFlash: () -> Unit,
        onToast: (String) -> Unit,
        onClose: () -> Unit,
    ) -> Unit = { _, settings, _, _, _, _, _, _, onClose ->
        PlaceholderSettingsOverlay(motionMode = MotionMode.byId(settings.motion), onClose = onClose)
    },
) {
    val store by settingsRepository.storeFlow.collectAsState(initial = HalftoneStore())
    val installedApps by appRepository.installedApps.collectAsState()
    val scope = rememberCoroutineScope()
    val iconPrinter = remember { HalftoneIconPrinter() }

    DisposableEffect(appRepository) {
        appRepository.startWatching()
        onDispose { appRepository.stopWatching() }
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

    val displayHour = previewPart?.let { DayPartCalculator.dayPartMiddle(it) / 60 } ?: now.hour
    val displayMinute = previewPart?.let { DayPartCalculator.dayPartMiddle(it) % 60 } ?: now.minute

    val resolvedThemeId = DayPartCalculator.resolveThemeId(
        choice = settings.theme,
        hour = displayHour,
        minute = displayMinute,
        sun = null,
        themes = settings.dayThemes,
    )
    val theme = HalftoneThemes.get(resolvedThemeId)
    val palette = rememberAnimatedHalftonePalette(theme)

    val chosenPattern = WallpaperPattern.byId(settings.pattern)
    val resolvedPattern = PatternResolver.resolvePattern(
        choice = chosenPattern,
        weatherIcon = "sun",
        baseRotationDeg = chosenPattern.defaultRotationDeg,
        isDay = true,
    )
    val motionMode = MotionMode.byId(settings.motion)
    val patternSize = PatternSize.byId(settings.psize)
    val warmTint = SettingsLogic.isQuietHour(
        hour = displayHour,
        enabled = settings.wind,
        fromHour = settings.quietFrom.toIntOrNull() ?: 22,
        toHour = settings.quietTo.toIntOrNull() ?: 5,
    )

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
            rendererOverride = rendererOverride,
        )

        HomeScreen(
            settings = settings,
            profile = activeProfile,
            placeName = store.place?.name ?: SettingsLogic.DEFAULT_PLACE.name,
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
            settingsOverlayContent(
                store,
                settings,
                previewPart,
                previewLate,
                { previewPart = it },
                { previewLate = it },
                { flashNonce++ },
                { msg -> showToast(msg) },
                {
                    activeLayer = ActiveLayer.HOME
                    homeFocusToken++
                },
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

@Composable
private fun PlaceholderSettingsOverlay(
    motionMode: MotionMode,
    onClose: () -> Unit,
) {
    val palette = LocalHalftonePalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.dim),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .padding(48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = "Settings",
                fontFamily = HalftoneTypography.Literata,
                fontSize = 60.sp,
                color = palette.ink,
            )
            Text(
                text = "Full Settings & About Halftone panel arrives in Issue #4.",
                fontSize = 26.sp,
                color = palette.soft,
            )
            Row {
                HalftoneFocusable(
                    onClick = onClose,
                    fillOverride = palette.ink,
                    contentColorOverride = palette.paper,
                    cornerRadius = 999.dp,
                    motionMode = motionMode,
                ) {
                    Text(
                        text = "Done",
                        fontSize = 26.sp,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}
