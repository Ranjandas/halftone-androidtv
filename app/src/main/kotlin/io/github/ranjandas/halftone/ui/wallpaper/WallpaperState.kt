package io.github.ranjandas.halftone.ui.wallpaper

import android.os.Build
import io.github.ranjandas.halftone.core.FallMotion
import io.github.ranjandas.halftone.core.HalftoneTheme
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PatternSize
import io.github.ranjandas.halftone.core.ResolvedPattern
import io.github.ranjandas.halftone.core.WallpaperPattern

enum class WallpaperRendererKind(val displayName: String) {
    AGSL_SHADER("AGSL GPU Shader (API 33+)"),
    HARDWARE_CANVAS("Hardware Canvas GPU (API 26–32)");

    companion object {
        fun forSdk(sdkInt: Int = Build.VERSION.SDK_INT): WallpaperRendererKind =
            if (sdkInt >= Build.VERSION_CODES.TIRAMISU) AGSL_SHADER else HARDWARE_CANVAS
    }
}

data class WallpaperState(
    val theme: HalftoneTheme,
    val resolvedPattern: ResolvedPattern,
    val patternSize: PatternSize,
    val motionMode: MotionMode,
    val warmNightTint: Boolean = false,
) {
    val pattern: WallpaperPattern get() = resolvedPattern.pattern
    val rotationDeg: Float get() = resolvedPattern.rotationDeg
    val fallMotion: FallMotion get() = resolvedPattern.fall
    val stepPx: Float get() = patternSize.stepPx
}
