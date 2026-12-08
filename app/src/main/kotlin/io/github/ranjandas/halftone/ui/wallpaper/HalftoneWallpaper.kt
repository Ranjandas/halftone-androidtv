package io.github.ranjandas.halftone.ui.wallpaper

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import io.github.ranjandas.halftone.core.FallMotion
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import kotlinx.coroutines.delay

/**
 * Full-bleed paper + halftone ink wallpaper.
 * Uses AGSL RuntimeShader on Android 13+ (API 33+) and Hardware Canvas on Android 8–12 (API 26–32).
 */
@Composable
fun HalftoneWallpaper(
    state: WallpaperState,
    modifier: Modifier = Modifier,
    rendererOverride: WallpaperRendererKind? = null,
) {
    val palette = LocalHalftonePalette.current
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    val animateLoop = state.motionMode != MotionMode.STILL || state.fallMotion != FallMotion.NONE
    LaunchedEffect(animateLoop, state.motionMode) {
        if (!animateLoop) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                elapsedSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
            }
        }
    }

    val blobs = remember(elapsedSec, state.motionMode) {
        BlobAnimator.evaluateBlobs(elapsedSec, state.motionMode)
    }
    val fallOffset = remember(elapsedSec, state.fallMotion, state.motionMode) {
        BlobAnimator.evaluateFallOffset(elapsedSec, state.fallMotion, state.motionMode)
    }

    val kind = rendererOverride ?: WallpaperRendererKind.forSdk()
    if (kind == WallpaperRendererKind.AGSL_SHADER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslWallpaperLayer(
            state = state,
            palette = palette,
            blobs = blobs,
            fallOffset = fallOffset,
            modifier = modifier,
        )
    } else {
        CanvasWallpaperFallbackLayer(
            state = state,
            palette = palette,
            blobs = blobs,
            fallOffset = fallOffset,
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
