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
            strokePath("M12 3l2.8 5.7 6.2.9-4.5 4.4 1 6.2L12 17.3 6.5 20.2l1-6.2L3 9.6l6.2-.9z")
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
                "M19.4 15a1.7 1.7 0 00.3 1.8l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.8-.3 " +
                    "1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1.1-1.5 1.7 1.7 0 00-1.8.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.8 " +
                    "1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.5-1.1 1.7 1.7 0 00-.3-1.8l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.8.3H9a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5 1.7 1.7 0 001.8-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.8V9a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z",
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

    val Cloud: ImageVector by lazy {
        buildIcon("cloud") {
            strokePath("M7 18a4.5 4.5 0 01-.6-9A6 6 0 0118 9.5 4.3 4.3 0 0117.5 18z")
        }
    }

    val Pc: ImageVector by lazy {
        buildIcon("pc") {
            strokePath("M8 4.5a3.5 3.5 0 014.9 3.1M5.5 3l.8 1M3 7.5h1")
            strokePath("M8 20a4 4 0 01-.4-8 5.2 5.2 0 0110 .6 3.7 3.7 0 01-.6 7.4z")
        }
    }

    val Rain: ImageVector by lazy {
        buildIcon("rain") {
            strokePath("M7 15a4.5 4.5 0 01-.6-9A6 6 0 0118 6.5 4.3 4.3 0 0117.5 15z")
            strokePath("M8 18l-1 3M12 18l-1 3M16 18l-1 3")
        }
    }

    val Fog: ImageVector by lazy {
        buildIcon("fog") {
            strokePath("M7 13a4.5 4.5 0 01-.6-9A6 6 0 0118 4.5 4.3 4.3 0 0117.5 13z")
            strokePath("M4 17h16M6 20.5h12")
        }
    }

    val Snow: ImageVector by lazy {
        buildIcon("snow") {
            strokePath("M7 15a4.5 4.5 0 01-.6-9A6 6 0 0118 6.5 4.3 4.3 0 0117.5 15z")
            strokePath("M8 18.5h.01M12 20.5h.01M16 18.5h.01M10 22h.01M14 22h.01", width = 2.6f)
        }
    }

    val Storm: ImageVector by lazy {
        buildIcon("storm") {
            strokePath("M7 15a4.5 4.5 0 01-.6-9A6 6 0 0118 6.5 4.3 4.3 0 0117.5 15z")
            strokePath("M12.5 15l-2.5 4h4l-2.5 4")
        }
    }

    val Pin: ImageVector by lazy {
        buildIcon("pin") {
            strokePath("M12 21s-6.5-6.1-6.5-11.2a6.5 6.5 0 0113 0C18.5 14.9 12 21 12 21z")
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
        "hdmi", "sun", "cloud", "pc", "rain", "fog", "snow", "storm", "pin", "search",
    )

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
        "cloud" -> Cloud
        "pc" -> Pc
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
