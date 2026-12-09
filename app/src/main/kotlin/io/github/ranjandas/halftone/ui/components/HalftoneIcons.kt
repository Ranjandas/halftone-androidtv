package io.github.ranjandas.halftone.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * All 19 SVG stroke icons from Halftone (`app/js/data.js`) plus the Session timer glyph (`index.html`).
 */
object HalftoneIcons {
    private val strokeBrush = SolidColor(Color.Black)

    private fun buildIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.strokePath(d: String, width: Float = 1.6f) {
        addPath(
            pathData = addPathNodes(d),
            fill = null,
            stroke = strokeBrush,
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }

    private fun roundRectPath(x: Float, y: Float, w: Float, h: Float, r: Float): String {
        val rx = r.coerceAtMost(w / 2f)
        val ry = r.coerceAtMost(h / 2f)
        return "M${x + rx} $y " +
            "h${w - 2 * rx} " +
            "a$rx $ry 0 0 1 $rx $ry " +
            "v${h - 2 * ry} " +
            "a$rx $ry 0 0 1 -$rx $ry " +
            "h-${w - 2 * rx} " +
            "a$rx $ry 0 0 1 -$rx -$ry " +
            "v-${h - 2 * ry} " +
            "a$rx $ry 0 0 1 $rx -$ry z"
    }

    private fun circlePath(cx: Float, cy: Float, r: Float): String =
        "M${cx - r} $cy a$r $r 0 1 0 ${2 * r} 0 a$r $r 0 1 0 -${2 * r} 0"

    val Tv: ImageVector by lazy {
        buildIcon("tv") {
            strokePath(roundRectPath(3f, 5f, 18f, 12f, 2f))
            strokePath("M8 21h8M12 17v4")
        }
    }

    val Play: ImageVector by lazy {
        buildIcon("play") {
            strokePath(roundRectPath(2.5f, 5f, 19f, 14f, 4f))
            strokePath("M10 9l5 3-5 3z")
        }
    }

    val Film: ImageVector by lazy {
        buildIcon("film") {
            strokePath(roundRectPath(3f, 4f, 18f, 16f, 2f))
            strokePath("M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4")
        }
    }

    val Star: ImageVector by lazy {
        buildIcon("star") {
            strokePath("M12 3 l2.8 5.7 6.2 0.9 -4.5 4.4 1 6.2 L12 17.3 6.5 20.2 l1 -6.2 L3 9.6 l6.2 -0.9 z")
        }
    }

    val Grid: ImageVector by lazy {
        buildIcon("grid") {
            strokePath(roundRectPath(4f, 4f, 7f, 7f, 1.5f))
            strokePath(roundRectPath(13f, 4f, 7f, 7f, 1.5f))
            strokePath(roundRectPath(4f, 13f, 7f, 7f, 1.5f))
            strokePath(roundRectPath(13f, 13f, 7f, 7f, 1.5f))
        }
    }

    val Music: ImageVector by lazy {
        buildIcon("music") {
            strokePath("M9 18V5l11-2v13")
            strokePath(circlePath(6f, 18f, 3f))
            strokePath(circlePath(17f, 16f, 3f))
        }
    }

    val Globe: ImageVector by lazy {
        buildIcon("globe") {
            strokePath(circlePath(12f, 12f, 9f))
            strokePath("M3 12h18M12 3c2.5 2.5 3.8 5.5 3.8 9s-1.3 6.5-3.8 9c-2.5-2.5-3.8-5.5-3.8-9S9.5 5.5 12 3z")
        }
    }

    val ImageIcon: ImageVector by lazy {
        buildIcon("image") {
            strokePath(roundRectPath(3f, 4f, 18f, 16f, 2f))
            strokePath(circlePath(9f, 10f, 2f))
            strokePath("M21 16l-5-5-9 9")
        }
    }

    val Gear: ImageVector by lazy {
        buildIcon("gear") {
            strokePath(circlePath(12f, 12f, 3f))
            strokePath(
                "M19.4 15 a1.7 1.7 0 0 0 0.3 1.8 l0.1 0.1 a2 2 0 1 1 -2.8 2.8 l-0.1 -0.1 a1.7 1.7 0 0 0 -1.8 -0.3 " +
                    "a1.7 1.7 0 0 0 -1 1.5 V21 a2 2 0 1 1 -4 0 v-0.1 a1.7 1.7 0 0 0 -1.1 -1.5 a1.7 1.7 0 0 0 -1.8 0.3 " +
                    "l-0.1 0.1 a2 2 0 1 1 -2.8 -2.8 l0.1 -0.1 a1.7 1.7 0 0 0 0.3 -1.8 a1.7 1.7 0 0 0 -1.5 -1 H3 " +
                    "a2 2 0 1 1 0 -4 h0.1 a1.7 1.7 0 0 0 1.5 -1.1 a1.7 1.7 0 0 0 -0.3 -1.8 l-0.1 -0.1 " +
                    "a2 2 0 1 1 2.8 -2.8 l0.1 0.1 a1.7 1.7 0 0 0 1.8 0.3 H9 a1.7 1.7 0 0 0 1 -1.5 V3 " +
                    "a2 2 0 1 1 4 0 v0.1 a1.7 1.7 0 0 0 1 1.5 a1.7 1.7 0 0 0 1.8 -0.3 l0.1 -0.1 " +
                    "a2 2 0 1 1 2.8 2.8 l-0.1 0.1 a1.7 1.7 0 0 0 -0.3 1.8 V9 a1.7 1.7 0 0 0 1.5 1 H21 " +
                    "a2 2 0 1 1 0 4 h-0.1 a1.7 1.7 0 0 0 -1.5 1 z",
            )
        }
    }

    val Hdmi: ImageVector by lazy {
        buildIcon("hdmi") {
            strokePath("M3 8h18v5l-3 3H6l-3-3z")
            strokePath("M7 11h10")
        }
    }

    val Sun: ImageVector by lazy {
        buildIcon("sun") {
            strokePath(circlePath(12f, 12f, 4.5f))
            strokePath("M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")
        }
    }

    val Moon: ImageVector by lazy {
        buildIcon("moon") {
            strokePath("M18.5 14.5 A7 7 0 0 1 9.5 5.5 A7 7 0 1 0 18.5 14.5 z")
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon("cloud") {
            strokePath("M7 18 a4.5 4.5 0 0 1 -0.6 -9 A6 6 0 0 1 18 9.5 A4.3 4.3 0 0 1 17.5 18 z")
        }
    }

    val Pc: ImageVector by lazy {
        buildIcon("pc") {
            strokePath("M8 4.5 a3.5 3.5 0 0 1 4.9 3.1 M5.5 3 l0.8 1 M3 7.5 h1")
            strokePath("M8 20 a4 4 0 0 1 -0.4 -8 a5.2 5.2 0 0 1 10 0.6 a3.7 3.7 0 0 1 -0.6 7.4 z")
        }
    }

    val MoonCloud: ImageVector by lazy {
        buildIcon("moon_cloud") {
            strokePath("M10.4 4.1 A3.8 3.8 0 0 1 6.2 8.9 A3.8 3.8 0 1 0 11.4 8.2")
            strokePath("M8 20 a4 4 0 0 1 -0.4 -8 a5.2 5.2 0 0 1 10 0.6 a3.7 3.7 0 0 1 -0.6 7.4 z")
        }
    }

    val Rain: ImageVector by lazy {
        buildIcon("rain") {
            strokePath("M7 15 a4.5 4.5 0 0 1 -0.6 -9 A6 6 0 0 1 18 6.5 A4.3 4.3 0 0 1 17.5 15 z")
            strokePath("M8 18 l-1 3 M12 18 l-1 3 M16 18 l-1 3")
        }
    }

    val Fog: ImageVector by lazy {
        buildIcon("fog") {
            strokePath("M7 13 a4.5 4.5 0 0 1 -0.6 -9 A6 6 0 0 1 18 4.5 A4.3 4.3 0 0 1 17.5 13 z")
            strokePath("M4 17 h16 M6 20.5 h12")
        }
    }

    val Snow: ImageVector by lazy {
        buildIcon("snow") {
            strokePath("M7 15 a4.5 4.5 0 0 1 -0.6 -9 A6 6 0 0 1 18 6.5 A4.3 4.3 0 0 1 17.5 15 z")
            strokePath("M8 18.5 h0.01 M12 20.5 h0.01 M16 18.5 h0.01 M10 22 h0.01 M14 22 h0.01", width = 2.6f)
        }
    }

    val Storm: ImageVector by lazy {
        buildIcon("storm") {
            strokePath("M7 15 a4.5 4.5 0 0 1 -0.6 -9 A6 6 0 0 1 18 6.5 A4.3 4.3 0 0 1 17.5 15 z")
            strokePath("M12.5 15 l-2.5 4 h4 l-2.5 4")
        }
    }

    val Pin: ImageVector by lazy {
        buildIcon("pin") {
            strokePath("M12 21 s-6.5 -6.1 -6.5 -11.2 a6.5 6.5 0 0 1 13 0 C18.5 14.9 12 21 12 21 z")
            strokePath(circlePath(12f, 9.8f, 2.3f))
        }
    }

    val Search: ImageVector by lazy {
        buildIcon("search") {
            strokePath(circlePath(11f, 11f, 6.5f))
            strokePath("M16 16l4.5 4.5")
        }
    }

    val Timer: ImageVector by lazy {
        buildIcon("timer") {
            strokePath(circlePath(12f, 13f, 8f))
            strokePath("M12 9v4l2.5 2.5M9 2h6")
        }
    }

    val ALL_KEYS: List<String> = listOf(
        "tv", "play", "film", "star", "grid", "music", "globe", "image", "gear",
        "hdmi", "sun", "moon", "cloud", "pc", "moon_cloud", "rain", "fog", "snow", "storm", "pin", "search",
    )

    fun weatherIconKey(iconKey: String, isDay: Boolean): String = if (isDay) {
        iconKey
    } else {
        when (iconKey) {
            "sun" -> "moon"
            "pc" -> "moon_cloud"
            else -> iconKey
        }
    }

    fun byKey(key: String): ImageVector? = when (key) {
        "tv" -> Tv
        "play" -> Play
        "film" -> Film
        "star" -> Star
        "grid" -> Grid
        "music" -> Music
        "globe" -> Globe
        "image" -> ImageIcon
        "gear" -> Gear
        "hdmi" -> Hdmi
        "sun" -> Sun
        "moon" -> Moon
        "cloud" -> Cloud
        "pc" -> Pc
        "moon_cloud" -> MoonCloud
        "rain" -> Rain
        "fog" -> Fog
        "snow" -> Snow
        "storm" -> Storm
        "pin" -> Pin
        "search" -> Search
        "timer" -> Timer
        else -> null
    }
}

@Composable
fun HalftoneVectorIcon(
    key: String,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val vector = HalftoneIcons.byKey(key) ?: return
    Image(
        imageVector = vector,
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier,
    )
}
