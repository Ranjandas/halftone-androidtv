package io.github.ranjandas.halftone.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import io.github.ranjandas.halftone.core.HalftoneTheme
import io.github.ranjandas.halftone.core.HalftoneThemes

@Immutable
data class HalftoneColors(
    val themeId: String,
    val themeName: String,
    val paper: Color,
    val ink: Color,
    val accent: Color,
    val c1: Color,
    val c2: Color,
    val c3: Color,
    val c4: Color,
    val c5: Color,
    val soft: Color,
    val rule: Color,
    val line: Color,
    val card: Color,
    val dim: Color,
    val blobOpacity: Float,
    val fibreOpacity: Float,
    val isDark: Boolean,
) {
    fun processColor(index: Int): Color {
        val list = listOf(c1, c2, c3, c4, c5)
        return list[((index % 5) + 5) % 5]
    }

    companion object {
        fun fromTheme(theme: HalftoneTheme): HalftoneColors {
            val d = theme.derivePalette()
            return HalftoneColors(
                themeId = theme.id,
                themeName = theme.name,
                paper = Color(d.paper),
                ink = Color(d.ink),
                accent = Color(d.accent),
                c1 = Color(d.c[0]),
                c2 = Color(d.c[1]),
                c3 = Color(d.c[2]),
                c4 = Color(d.c[3]),
                c5 = Color(d.c[4]),
                soft = Color(d.soft),
                rule = Color(d.rule),
                line = Color(d.line),
                card = Color(d.card),
                dim = Color(d.dim),
                blobOpacity = d.blobOpacity,
                fibreOpacity = d.fibreOpacity,
                isDark = d.isDark,
            )
        }
    }
}

val LocalHalftonePalette = compositionLocalOf {
    HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
}

/**
 * Resolves the target [HalftoneColors] in a single composition so changing themes never triggers
 * per-frame recompositions across the whole UI tree (#120). Visual 600 ms palette crossfading is
 * performed in the GPU draw phase by [TvStageLayout].
 */
@Composable
fun rememberAnimatedHalftonePalette(theme: HalftoneTheme): HalftoneColors =
    remember(theme) { HalftoneColors.fromTheme(theme) }
