package io.github.ranjandas.halftone.ui.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createComposeRule
import io.github.ranjandas.halftone.core.HalftoneThemes
import io.github.ranjandas.halftone.core.colorMix
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.TvStageLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HalftoneFocusableContrastTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `primary ink buttons keep paper text at rest and switch to accent fill with ink text on focus`() {
        for (theme in HalftoneThemes.ALL) {
            val palette = HalftoneColors.fromTheme(theme)

            val unfocused = resolveFocusableStyle(
                palette = palette,
                accentColor = palette.accent,
                focused = false,
                selected = false,
                tinted = true,
                fillOverride = palette.ink,
                contentColorOverride = palette.paper,
            )
            assertEquals("Resting primary fill on ${theme.id}", palette.ink, unfocused.baseFill)
            assertEquals("Resting primary content color on ${theme.id}", palette.paper, unfocused.contentColor)

            val focused = resolveFocusableStyle(
                palette = palette,
                accentColor = palette.accent,
                focused = true,
                selected = false,
                tinted = true,
                fillOverride = palette.ink,
                contentColorOverride = palette.paper,
            )
            assertNotEquals("Focused primary button must override ink fill on ${theme.id}", palette.ink, focused.baseFill)
            assertEquals(
                "Focused primary fill mix on ${theme.id}",
                Color(colorMix(palette.accent.toArgb(), palette.paper.toArgb(), FOCUSED_FILL_MIX)),
                focused.baseFill,
            )
            assertEquals("Focused primary content color on ${theme.id}", palette.ink, focused.contentColor)
        }
    }

    @Test
    fun `TvStageLayout leaves LocalTextStyle color unspecified so primary button Text inherits LocalContentColor`() {
        val palette = HalftoneColors.fromTheme(HalftoneThemes.NEWSPRINT)
        val requester = FocusRequester()
        var stageTextColor: Color = Color.Magenta
        var buttonContentColor: Color = Color.Magenta
        var buttonFocused = false

        composeRule.setContent {
            TvStageLayout(palette = palette) {
                stageTextColor = LocalTextStyle.current.color
                HalftoneFocusable(
                    onClick = {},
                    fillOverride = palette.ink,
                    contentColorOverride = palette.paper,
                    onFocusChanged = { buttonFocused = it },
                    modifier = Modifier.focusRequester(requester),
                ) {
                    buttonContentColor = LocalContentColor.current
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(Color.Unspecified, stageTextColor)
        assertEquals(palette.paper, buttonContentColor)

        composeRule.runOnIdle { requester.requestFocus() }
        composeRule.waitForIdle()
        assertTrue(buttonFocused)
        assertEquals(palette.ink, buttonContentColor)
    }

    @Test
    fun `focused fill and translucent halftone dots meet WCAG AA contrast across all 6 themes and process inks`() {
        for (theme in HalftoneThemes.ALL) {
            val palette = HalftoneColors.fromTheme(theme)
            val candidates = theme.processArgbs + theme.accentArgb
            for ((idx, argb) in candidates.withIndex()) {
                val style = resolveFocusableStyle(
                    palette = palette,
                    accentColor = Color(argb),
                    focused = true,
                    selected = false,
                    tinted = true,
                    fillOverride = null,
                    contentColorOverride = null,
                )
                val fillContrast = wcagContrast(style.contentColor, style.baseFill)
                assertTrue(
                    "Theme ${theme.id} ink #$idx fill contrast $fillContrast < 4.5",
                    fillContrast >= 4.5,
                )
                val dotOverFill = compositeOver(style.dotColor, style.baseFill)
                val dotContrast = wcagContrast(style.contentColor, dotOverFill)
                assertTrue(
                    "Theme ${theme.id} ink #$idx dot contrast $dotContrast < 4.5",
                    dotContrast >= 4.5,
                )
            }
        }
    }

    private fun compositeOver(fg: Color, bg: Color): Color {
        val a = fg.alpha
        val inv = 1f - a
        return Color(
            red = fg.red * a + bg.red * inv,
            green = fg.green * a + bg.green * inv,
            blue = fg.blue * a + bg.blue * inv,
            alpha = 1f,
        )
    }

    private fun wcagContrast(a: Color, b: Color): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(c: Color): Double {
        fun lin(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }
}
