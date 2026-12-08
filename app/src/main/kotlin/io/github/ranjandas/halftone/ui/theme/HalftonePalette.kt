package io.github.ranjandas.halftone.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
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

@Composable
fun rememberAnimatedHalftonePalette(theme: HalftoneTheme): HalftoneColors {
    val target = HalftoneColors.fromTheme(theme)
    val spec = tween<Color>(durationMillis = 600)
    val fSpec = tween<Float>(durationMillis = 600)

    val paper by animateColorAsState(target.paper, spec, label = "paper")
    val ink by animateColorAsState(target.ink, spec, label = "ink")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val c1 by animateColorAsState(target.c1, spec, label = "c1")
    val c2 by animateColorAsState(target.c2, spec, label = "c2")
    val c3 by animateColorAsState(target.c3, spec, label = "c3")
    val c4 by animateColorAsState(target.c4, spec, label = "c4")
    val c5 by animateColorAsState(target.c5, spec, label = "c5")
    val soft by animateColorAsState(target.soft, spec, label = "soft")
    val rule by animateColorAsState(target.rule, spec, label = "rule")
    val line by animateColorAsState(target.line, spec, label = "line")
    val card by animateColorAsState(target.card, spec, label = "card")
    val dim by animateColorAsState(target.dim, spec, label = "dim")
    val blobOpacity by animateFloatAsState(target.blobOpacity, fSpec, label = "blobOpacity")
    val fibreOpacity by animateFloatAsState(target.fibreOpacity, fSpec, label = "fibreOpacity")

    return HalftoneColors(
        themeId = target.themeId,
        themeName = target.themeName,
        paper = paper,
        ink = ink,
        accent = accent,
        c1 = c1,
        c2 = c2,
        c3 = c3,
        c4 = c4,
        c5 = c5,
        soft = soft,
        rule = rule,
        line = line,
        card = card,
        dim = dim,
        blobOpacity = blobOpacity,
        fibreOpacity = fibreOpacity,
        isDark = target.isDark,
    )
}
