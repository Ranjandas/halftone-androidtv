package io.github.ranjandas.halftone.dream

import android.service.dreams.DreamService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.ranjandas.halftone.core.DayPart
import io.github.ranjandas.halftone.core.DayPartCalculator
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.HomeSection
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternResolver
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.SettingsLogic
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.data.SettingsRepository
import io.github.ranjandas.halftone.data.WeatherRepository
import io.github.ranjandas.halftone.ui.overlays.AmbientOverlay
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import io.github.ranjandas.halftone.ui.theme.rememberAnimatedHalftonePalette
import io.github.ranjandas.halftone.ui.wallpaper.EInkFlashOverlay
import io.github.ranjandas.halftone.ui.wallpaper.HalftoneWallpaper
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperState
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Android TV native system screensaver (`DreamService`) hosting Halftone's living paper wallpaper
 * and drifting Ambient clock + cached weather summary.
 */
class HalftoneDreamService : DreamService() {

    private var dreamOwner: DreamLifecycleOwner? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = true

        val owner = DreamLifecycleOwner()
        dreamOwner = owner
        owner.performRestore()
        owner.handleEvent(Lifecycle.Event.ON_CREATE)

        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(owner)
            decor.setViewTreeViewModelStoreOwner(owner)
            decor.setViewTreeSavedStateRegistryOwner(owner)
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { HalftoneDreamContent() }
        }
        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        dreamOwner?.handleEvent(Lifecycle.Event.ON_START)
        dreamOwner?.handleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        dreamOwner?.handleEvent(Lifecycle.Event.ON_PAUSE)
        dreamOwner?.handleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        dreamOwner?.handleEvent(Lifecycle.Event.ON_DESTROY)
        dreamOwner?.clear()
        dreamOwner = null
        super.onDetachedFromWindow()
    }

    @Composable
    private fun HalftoneDreamContent() {
        val settingsRepository = remember { SettingsRepository(applicationContext) }
        val weatherRepository = remember { WeatherRepository(applicationContext) }

        val store by settingsRepository.storeFlow.collectAsState(initial = HalftoneStore())
        val weatherState by weatherRepository.state.collectAsState()
        val activePlace = store.place ?: SettingsLogic.DEFAULT_PLACE
        val activeProfile = remember(store) {
            store.profiles.firstOrNull { it.id == store.cur } ?: store.profiles.first()
        }
        val settings = remember(store, activeProfile) {
            SettingsLogic.mergeSettings(
                defaults = SettingsLogic.defaultProfileSettings(activeProfile.kids),
                patch = store.data[store.cur],
            )
        }

        var now by remember { mutableStateOf(ZonedDateTime.now()) }
        var lastMinute by remember { mutableIntStateOf(now.minute) }
        var nudgeDp by remember { mutableStateOf(SettingsLogic.ambientNudge()) }
        var flashNonce by remember { mutableIntStateOf(0) }

        LaunchedEffect(activePlace) {
            weatherRepository.loadCached(activePlace)
        }

        LaunchedEffect(settings.motion) {
            while (true) {
                val current = ZonedDateTime.now()
                now = current
                if (current.minute != lastMinute) {
                    lastMinute = current.minute
                    nudgeDp = SettingsLogic.ambientNudge()
                    if (MotionMode.byId(settings.motion) != MotionMode.STILL) {
                        flashNonce++
                    }
                }
                delay(1000L)
            }
        }

        val wx = weatherState.cache?.data
        val todayIso = now.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val sunToday = DayPartCalculator.sunTimes(wx?.days, wx?.sunrise, wx?.sunset, todayIso)
        val effectiveThemeChoice = if (store.seasonalForAll) HalftoneThemes.CHRISTMAS.id else settings.theme
        val themeId = DayPartCalculator.resolveThemeId(
            choice = effectiveThemeChoice,
            hour = now.hour,
            minute = now.minute,
            sun = sunToday,
            themes = settings.dayThemes,
        )
        val currentDayPart = DayPartCalculator.dayPartAt(now.hour * 60 + now.minute, sunToday)
        val theme = if (themeId == HalftoneThemes.CHRISTMAS.id && currentDayPart == DayPart.NIGHT) {
            HalftoneThemes.CHRISTMAS_NIGHT
        } else {
            HalftoneThemes.get(themeId)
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
        val warmTint = SettingsLogic.isQuietHour(
            hour = now.hour,
            enabled = settings.wind,
            fromHour = settings.quietFrom.toIntOrNull() ?: 22,
            toHour = settings.quietTo.toIntOrNull() ?: 5,
        )

        val wallpaperState = WallpaperState(
            theme = theme,
            resolvedPattern = resolvedPattern,
            patternSize = PatternSize.byId(settings.psize),
            motionMode = motionMode,
            warmNightTint = warmTint,
        )

        TvStageLayout(
            palette = palette,
            animatePaletteTransition = motionMode != MotionMode.STILL,
        ) {
            HalftoneWallpaper(state = wallpaperState)
            AmbientOverlay(
                now = now,
                h24 = settings.h24,
                unit = settings.unit,
                placeName = activePlace.name,
                forecast = wx,
                showWeather = settings.show[HomeSection.WEATHER.key] != false,
                nudgeDp = nudgeDp,
                isQuietHours = SettingsLogic.isQuietHour(
                    hour = now.hour,
                    enabled = settings.wind,
                    fromHour = settings.quietFrom.toIntOrNull() ?: 22,
                    toHour = settings.quietTo.toIntOrNull() ?: 5,
                ),
                showHint = false,
            )
            EInkFlashOverlay(
                flashNonce = flashNonce,
                motionMode = motionMode,
            )
        }
    }
}

private class DreamLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    fun performRestore() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
    }

    fun handleEvent(event: Lifecycle.Event) {
        lifecycleRegistry.handleLifecycleEvent(event)
    }

    fun clear() {
        viewModelStore.clear()
    }
}
