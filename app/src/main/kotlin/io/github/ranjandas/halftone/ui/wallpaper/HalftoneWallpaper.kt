package io.github.ranjandas.halftone.ui.wallpaper

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import io.github.ranjandas.halftone.core.FallMotion
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import kotlinx.coroutines.delay

/**
 * Full-bleed paper + halftone ink wallpaper.
 * Uses AGSL RuntimeShader on Android 13+ (API 33+) and Hardware Canvas on Android 8–12 (API 26–32),
 * plus a dedicated seasonal Compose Canvas layer for the Christmas theme.
 * Supports gentle 900ms out-and-in ink crossfade when weather conditions turn.
 */
@Composable
fun HalftoneWallpaper(
    state: WallpaperState,
    modifier: Modifier = Modifier,
    weatherFadeNonce: Int = 0,
    rendererOverride: WallpaperRendererKind? = null,
) {
    val palette = LocalHalftonePalette.current
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    val latestState by rememberUpdatedState(state)
    var lastHandledNonce by remember { mutableIntStateOf(weatherFadeNonce) }
    var isCrossfading by remember { mutableStateOf(false) }
    var displayedState by remember { mutableStateOf(state) }
    val inkAlpha = remember { Animatable(1f) }

    LaunchedEffect(weatherFadeNonce) {
        if (weatherFadeNonce != lastHandledNonce && weatherFadeNonce > 0 && latestState.motionMode != MotionMode.STILL) {
            isCrossfading = true
            lastHandledNonce = weatherFadeNonce
            try {
                inkAlpha.animateTo(0f, animationSpec = tween(durationMillis = 900))
                displayedState = latestState
                inkAlpha.animateTo(1f, animationSpec = tween(durationMillis = 900))
            } finally {
                displayedState = latestState
                isCrossfading = false
            }
        } else {
            lastHandledNonce = weatherFadeNonce
            displayedState = latestState
            inkAlpha.snapTo(1f)
            isCrossfading = false
        }
    }

    LaunchedEffect(state) {
        if (!isCrossfading && weatherFadeNonce == lastHandledNonce) {
            displayedState = state
        }
    }

    val isChristmas = displayedState.theme.id == HalftoneThemes.CHRISTMAS.id
    val effectiveMotion = HalftoneThemes.resolveEffectiveMotionMode(displayedState.theme.id, displayedState.motionMode)
    val animateLoop = effectiveMotion != MotionMode.STILL || (!isChristmas && displayedState.fallMotion != FallMotion.NONE)
    LaunchedEffect(animateLoop, effectiveMotion, displayedState.fallMotion, isChristmas) {
        if (!animateLoop) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        if (effectiveMotion == MotionMode.EINK && displayedState.fallMotion == FallMotion.NONE) {
            var lastStep = -1
            while (true) {
                val sec = ((System.nanoTime() - startNanos) / 1_000_000_000.0).toFloat()
                val step = (sec / 8f).toInt()
                if (step != lastStep) {
                    lastStep = step
                    elapsedSec = sec
                }
                delay(500L)
            }
        } else {
            val minFrameDeltaNs = if (!isChristmas && displayedState.fallMotion != FallMotion.NONE) 0L else 32_000_000L
            var lastUpdateNanos = startNanos
            while (true) {
                withFrameNanos { frameNanos ->
                    if (frameNanos - lastUpdateNanos >= minFrameDeltaNs) {
                        lastUpdateNanos = frameNanos
                        elapsedSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
                    }
                }
            }
        }
    }

    if (isChristmas) {
        ChristmasWallpaperLayer(
            motionMode = effectiveMotion,
            palette = palette,
            elapsedSecProvider = { elapsedSec },
            inkAlphaProvider = { inkAlpha.value },
            modifier = modifier,
        )
        return
    }

    val kind = rendererOverride ?: WallpaperRendererKind.forSdk()
    if (kind == WallpaperRendererKind.AGSL_SHADER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslWallpaperLayer(
            state = displayedState,
            palette = palette,
            elapsedSecProvider = { elapsedSec },
            inkAlphaProvider = { inkAlpha.value },
            modifier = modifier,
        )
    } else {
        CanvasWallpaperFallbackLayer(
            state = displayedState,
            palette = palette,
            elapsedSecProvider = { elapsedSec },
            inkAlphaProvider = { inkAlpha.value },
            modifier = modifier,
        )
    }
}

/**
 * 450ms 3-step e-ink screen refresh flash (`ink 0.9` -> `paper 0.15` -> clear),
 * skipped when [motionMode] is [MotionMode.STILL].
 */
@Composable
fun EInkFlashOverlay(
    flashNonce: Int,
    motionMode: MotionMode,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    var colorAlpha by remember { mutableFloatStateOf(0f) }
    var isPaperPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(flashNonce, motionMode) {
        if (flashNonce <= 0 || motionMode == MotionMode.STILL) {
            colorAlpha = 0f
            return@LaunchedEffect
        }
        isPaperPhase = 0f
        colorAlpha = 0.90f
        delay(150)
        isPaperPhase = 1f
        colorAlpha = 0.15f
        delay(150)
        colorAlpha = 0f
    }

    if (colorAlpha > 0f) {
        val c = if (isPaperPhase > 0.5f) palette.paper else palette.ink
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(c.copy(alpha = colorAlpha)),
        )
    }
}
