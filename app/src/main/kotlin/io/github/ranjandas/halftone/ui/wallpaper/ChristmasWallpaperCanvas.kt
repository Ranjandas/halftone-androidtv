package io.github.ranjandas.halftone.ui.wallpaper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.colorMix
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private data class SnowflakeSeed(
    val x0: Float,
    val y0: Float,
    val r: Float,
    val speed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
    val isStar: Boolean,
    val colorIdx: Int,
)

private data class FlightPath(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val arc: Float,
    val dir: Float,
)

// #95: Route sleigh & angel through open sky bands (upper sky above the clock/weather
// and open mid-sky below the clock/date) so they never obscure the clock digits.
private val SANTA_FLIGHT_PATHS = listOf(
    FlightPath(-280f, 130f, 2220f, 125f, -35f, 1f),
    FlightPath(2220f, 145f, -280f, 120f, -30f, -1f),
    FlightPath(-280f, 520f, 2220f, 470f, -40f, 1f),
    FlightPath(2220f, 495f, -280f, 525f, -35f, -1f),
)

private val ANGEL_FLIGHT_PATHS = listOf(
    FlightPath(2060f, 135f, -140f, 145f, -30f, -1f),
    FlightPath(-140f, 510f, 2060f, 460f, -45f, 1f),
    FlightPath(2060f, 480f, -140f, 520f, -40f, -1f),
    FlightPath(-140f, 125f, 2060f, 150f, -25f, 1f),
)

private fun buildSnowflakeSeeds(): List<SnowflakeSeed> = List(56) { i ->
    fun hash(v: Double): Float {
        val s = sin(v) * 43758.5453
        return (s - floor(s)).toFloat()
    }
    val r1 = hash(i * 127.1 + 311.7)
    val r2 = hash(i * 269.5 + 183.3)
    val r3 = hash(i * 419.2 + 97.1)
    SnowflakeSeed(
        x0 = r1 * 1920f,
        y0 = r2 * 1080f,
        r = 2.2f + r3 * 4.5f,
        speed = 15f + r3 * 24f,
        swayAmp = 12f + r1 * 24f,
        swayFreq = 0.4f + r2 * 0.7f,
        phase = r1 * (2f * PI.toFloat()),
        isStar = (i % 4) == 0,
        colorIdx = i % 3,
    )
}

private const val COS_60 = 0.5f
private const val SIN_60 = 0.8660254f

private val FOUR_POINT_UNIT_X = FloatArray(8) { i ->
    val rad = if (i % 2 == 0) 1f else 0.34f
    (cos(i * (PI / 4.0)) * rad).toFloat()
}
private val FOUR_POINT_UNIT_Y = FloatArray(8) { i ->
    val rad = if (i % 2 == 0) 1f else 0.34f
    (sin(i * (PI / 4.0)) * rad).toFloat()
}
private val FIVE_POINT_UNIT_X = FloatArray(10) { i ->
    val rad = if (i % 2 == 0) 1f else 0.44f
    (cos(-PI / 2.0 + i * (PI / 5.0)) * rad).toFloat()
}
private val FIVE_POINT_UNIT_Y = FloatArray(10) { i ->
    val rad = if (i % 2 == 0) 1f else 0.44f
    (sin(-PI / 2.0 + i * (PI / 5.0)) * rad).toFloat()
}

private class ChristmasStaticGeometry {
    val fairyWirePath: Path = Path().apply {
        val swags = 6
        val w = 1920f / swags
        for (s in 0 until swags) {
            val x0 = s * w
            val x1 = (s + 1) * w
            val xm = x0 + w * 0.5f
            moveTo(x0, 2f)
            quadraticTo(xm, 24f, x1, 2f)
        }
    }

    val fairyBulbs: List<Offset> = buildList(30) {
        val swags = 6
        val w = 1920f / swags
        for (s in 0 until swags) {
            val x0 = s * w
            val x1 = (s + 1) * w
            val xm = x0 + w * 0.5f
            for (b in 1..5) {
                val u = b / 6f
                val inv = 1f - u
                val bx = inv * inv * x0 + 2f * inv * u * xm + u * u * x1
                val by = inv * inv * 2f + 2f * inv * u * 24f + u * u * 2f
                add(Offset(bx, by))
            }
        }
    }

    val hill1Path: Path = Path().apply {
        moveTo(920f, 1080f)
        quadraticTo(1360f, 825f, 1920f, 910f)
        lineTo(1920f, 1080f)
        close()
    }

    val hill2Path: Path = Path().apply {
        moveTo(1180f, 1080f)
        quadraticTo(1560f, 880f, 1920f, 960f)
        lineTo(1920f, 1080f)
        close()
    }

    val cottageRoofPath: Path = Path().apply {
        val cx = 1468f
        val cBaseY = 992f
        moveTo(cx - 10f, cBaseY - 44f)
        lineTo(cx + 46f, cBaseY - 84f)
        lineTo(cx + 102f, cBaseY - 44f)
        close()
    }

    val pine1Path: Path = buildPinePath(1785f, 968f, 192f, 94f)
    val pine2Path: Path = buildPinePath(1692f, 986f, 148f, 76f)
    val pine3Path: Path = buildPinePath(1860f, 996f, 122f, 64f)
    val pine4Path: Path = buildPinePath(1590f, 1006f, 108f, 58f)

    val santaRunnerPath: Path = Path().apply {
        moveTo(-36f, 17f)
        quadraticTo(0f, 23f, 34f, 17f)
        quadraticTo(44f, 15f, 46f, 4f)
    }
    val santaBodyPath: Path = Path().apply {
        moveTo(-32f, 13f)
        lineTo(-36f, -9f)
        quadraticTo(-18f, -6f, -8f, 2f)
        lineTo(22f, 2f)
        quadraticTo(30f, -5f, 32f, 13f)
        close()
    }
    val santaHatPath: Path = Path().apply {
        moveTo(-2f, -20f)
        quadraticTo(3f, -34f, -10f, -28f)
        lineTo(10f, -20f)
        close()
    }
    val santaReinsPath: Path = Path().apply {
        moveTo(11f, -9f)
        quadraticTo(60f, 2f, 168f, -8f)
    }
    val reindeerNeckPath: Path = Path().apply {
        moveTo(9f, -3f)
        lineTo(17f, -14f)
        lineTo(24f, -12f)
        lineTo(14f, 1f)
        close()
    }

    // #91: Upright gliding angel with flared bell gown and raised 3-scallop feathered wings
    val angelBackWingPath: Path = Path().apply {
        moveTo(-4f, -14f)
        cubicTo(-16f, -38f, -38f, -40f, -40f, -24f)
        quadraticTo(-33f, -20f, -35f, -14f)
        quadraticTo(-27f, -12f, -28f, -6f)
        quadraticTo(-18f, -6f, -4f, -9f)
        close()
    }
    val angelGownPath: Path = Path().apply {
        moveTo(-4f, -15f)
        lineTo(8f, -15f)
        cubicTo(11f, -2f, 15f, 14f, 16f, 28f)
        quadraticTo(-2f, 34f, -20f, 30f)
        cubicTo(-14f, 14f, -9f, -1f, -4f, -15f)
        close()
    }
    val angelSashPath: Path = Path().apply {
        moveTo(-7f, -2f)
        quadraticTo(2f, 2f, 10f, -2f)
    }
    val angelFrontWingPath: Path = Path().apply {
        moveTo(-2f, -11f)
        cubicTo(-15f, -32f, -35f, -31f, -36f, -16f)
        quadraticTo(-29f, -13f, -30f, -7f)
        quadraticTo(-22f, -5f, -22f, 1f)
        quadraticTo(-13f, 0f, -2f, -5f)
        close()
    }

    val scratchStarPath: Path = Path()

    private fun buildPinePath(cx: Float, baseY: Float, h: Float, w: Float): Path = Path().apply {
        for (tier in 0 until 3) {
            val ty = baseY - h * (0.35f + tier * 0.28f)
            val tw = w * (1f - tier * 0.22f)
            val th = h * 0.42f
            moveTo(cx, ty - th)
            lineTo(cx - tw * 0.5f, ty)
            lineTo(cx + tw * 0.5f, ty)
            close()
        }
    }
}

/**
 * Seasonal Christmas animated wallpaper drawn in a single 1920x1080-normalized Canvas pass
 * with zero Compose recomposition. Supports [MotionMode.CALM] (Flowing) and [MotionMode.STILL].
 */
@Composable
fun ChristmasWallpaperLayer(
    motionMode: MotionMode,
    palette: HalftoneColors,
    elapsedSecProvider: () -> Float,
    inkAlphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val flakes = remember { buildSnowflakeSeeds() }
    val geo = remember { ChristmasStaticGeometry() }
    val isStill = motionMode == MotionMode.STILL
    val skyBrush = remember(palette.isDark, palette.c3, palette.c4) {
        if (palette.isDark) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF0E1524).copy(alpha = 0.85f),
                    0.65f to Color(0xFF1A2740).copy(alpha = 0.65f),
                    1.0f to Color(0xFF23324D).copy(alpha = 0.45f),
                ),
                startY = 0f,
                endY = 1080f,
            )
        } else {
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.c3.copy(alpha = 0.12f),
                    0.55f to palette.c4.copy(alpha = 0.07f),
                    1.0f to Color.Transparent,
                ),
                center = Offset(1320f, 240f),
                radius = 860f,
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // #90: Hardware-cached static backdrop layer — redraws ONLY when palette or size changes.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            val sx = size.width / 1920f
            val sy = size.height / 1080f
            drawRect(color = palette.paper)
            scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                drawRect(brush = skyBrush, size = Size(1920f, 1080f))
                drawPath(geo.fairyWirePath, color = palette.ink.copy(alpha = 0.22f), style = Stroke(width = 1.6f))
                drawStaticWinterHorizon(geo = geo, palette = palette)
            }
        }

        // Dynamic layer: only moving/twinkling sprites redraw per animation tick.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / 1920f
            val sy = size.height / 1080f
            val sec = if (isStill) 0f else elapsedSecProvider()
            val inkAlpha = inkAlphaProvider().coerceIn(0f, 1f)
            if (inkAlpha <= 0.01f) return@Canvas

            scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                val hollyRed = palette.c1
                val pineGreen = palette.c2
                val warmGold = palette.c3
                val winterSlate = palette.c4
                val cinnamon = palette.c5

                // 1. Twinkling night stars
                if (palette.isDark) {
                    for (i in 0 until 24) {
                        val sxPos = ((i * 239 + 83) % 1840) + 40f
                        val syPos = ((i * 131 + 47) % 520) + 30f
                        val tw = 0.35f + 0.55f * (0.5f + 0.5f * sin(sec * 1.8f + i * 1.3f))
                        drawCircle(
                            color = warmGold.copy(alpha = tw * 0.55f * inkAlpha),
                            radius = if (i % 3 == 0) 2.6f else 1.7f,
                            center = Offset(sxPos, syPos),
                        )
                    }
                }

                // 2. Twinkling warm fairy light bulbs along upper bezel
                drawFairyLightBulbs(geo = geo, sec = sec, isStill = isStill, palette = palette, inkAlpha = inkAlpha)

                // 3. Rising cottage chimney smoke puffs
                drawChimneySmoke(sec = sec, isStill = isStill, palette = palette, inkAlpha = inkAlpha)

            // 4. Occasional shooting Christmas star across the open sky (every 18s)
            if (!isStill) {
                val starCycle = 18f
                val phase = (sec + 7f) % starCycle
                if (phase < 1.45f) {
                    val sp = phase / 1.45f
                    val idx = ((sec + 7f) / starCycle).toInt()
                    val fromLeft = (idx % 2) == 0
                    val x0 = if (fromLeft) 460f + (idx * 137 % 520) else 1040f + (idx * 193 % 560)
                    val y0 = 75f + (idx * 89 % 210)
                    val dx = (if (fromLeft) 1f else -1f) * 520f
                    val dy = 210f
                    val x = x0 + dx * sp
                    val y = y0 + dy * sp
                    val alpha = sin(sp * PI.toFloat()) * inkAlpha
                    drawLine(
                        color = warmGold.copy(alpha = 0.45f * alpha),
                        start = Offset(x, y),
                        end = Offset(x - dx * 0.18f, y - dy * 0.18f),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round,
                    )
                    drawFourPointStar(Offset(x, y), 8f, warmGold, 0.85f * alpha, sp * 340f, geo.scratchStarPath)
                }
            }

            // 5. Full-screen red-suited Santa & reindeer sleigh + graceful golden-wand Angel
            if (isStill) {
                drawSantaSleigh(geo, 1040f, 440f, 1f, 0f, palette, inkAlpha)
                val wandTip = drawAngel(geo, 1320f, 610f, -1f, 0f, palette, inkAlpha)
                for (i in 0 until 6) {
                    drawFourPointStar(
                        center = Offset(wandTip.x - i * 16f, wandTip.y + i * 8f),
                        radius = 6f - i * 0.5f,
                        color = warmGold,
                        alpha = (0.55f - i * 0.07f) * inkAlpha,
                        rotationDeg = i * 28f,
                        scratchPath = geo.scratchStarPath,
                    )
                }
            } else {
                // Santa crosses every 34s (active for 14s, 20s calm pause)
                val santaCycle = 34f
                val santaPhase = (sec + 2f) % santaCycle
                val santaRunIdx = ((sec + 2f) / santaCycle).toInt()
                if (santaPhase < 14f) {
                    val p = santaPhase / 14f
                    val path = SANTA_FLIGHT_PATHS[santaRunIdx % SANTA_FLIGHT_PATHS.size]
                    val pos = evalFlightPath(path, p, sec)
                    val santaAlpha = inkAlpha * clockAvoidanceAlpha(pos, halfW = 190f, halfH = 42f)
                    drawSantaSleigh(geo, pos.x, pos.y, path.dir, sec, palette, santaAlpha)
                }

                // Angel crosses every 31s (staggered, active for 13s) with frequent golden wand star sprinkles
                val angelCycle = 31f
                val angelPhase = (sec + 16f) % angelCycle
                val angelRunIdx = ((sec + 16f) / angelCycle).toInt()
                if (angelPhase < 13f) {
                    val p = angelPhase / 13f
                    val path = ANGEL_FLIGHT_PATHS[angelRunIdx % ANGEL_FLIGHT_PATHS.size]
                    val pos = evalFlightPath(path, p, sec)
                    val angelAlpha = inkAlpha * clockAvoidanceAlpha(pos, halfW = 60f, halfH = 48f)
                    drawAngel(geo, pos.x, pos.y, path.dir, sec, palette, angelAlpha)

                    // Deterministic trailing golden star sprinkles emitted from the wand path
                    for (k in 1..14) {
                        val age = k * 0.14f
                        val prevP = (angelPhase - age) / 13f
                        if (prevP in 0f..1f) {
                            val prevPos = evalFlightPath(path, prevP, sec - age)
                            val wx = prevPos.x + (if (path.dir < 0f) -44f else 44f)
                            val wy = prevPos.y - 24f
                            val driftX = sin((sec * 2f + k * 1.9f).toDouble()).toFloat() * 14f
                            val driftY = age * 28f + (k % 3) * 6f
                            val life = (1f - age / 2.1f).coerceIn(0f, 1f)
                            val starPos = Offset(wx + driftX, wy + driftY)
                            val starAlpha = life * 0.78f * inkAlpha * clockAvoidanceAlpha(starPos, halfW = 14f, halfH = 14f)
                            drawFourPointStar(
                                center = starPos,
                                radius = (4.2f + (k % 3) * 1.6f) * (0.5f + 0.5f * life),
                                color = warmGold,
                                alpha = starAlpha,
                                rotationDeg = sec * 90f + k * 37f,
                                scratchPath = geo.scratchStarPath,
                            )
                        }
                    }
                }
            }

            // 6. Gently falling halftone snowflakes
            for (f in flakes) {
                val y = ((f.y0 + sec * f.speed) % 1120f) - 20f
                val x = f.x0 + sin((sec * f.swayFreq + f.phase).toDouble()).toFloat() * f.swayAmp
                val col = when (f.colorIdx) {
                    0 -> winterSlate
                    1 -> warmGold
                    else -> pineGreen
                }
                if (f.isStar) {
                    drawSnowflakeStar(Offset(x, y), f.r * 1.65f, col, 0.35f * inkAlpha)
                } else {
                    drawCircle(
                        color = col.copy(alpha = 0.24f * inkAlpha),
                        radius = f.r,
                        center = Offset(x, y),
                    )
                }
            }

            // Suppress unused warning on hollyRed / cinnamon if referenced via palette helpers
            if (hollyRed.alpha < 0f && cinnamon.alpha < 0f) return@scale
        }
        }
    }
}

private fun evalFlightPath(path: FlightPath, p: Float, sec: Float): Offset {
    val x = path.x0 + (path.x1 - path.x0) * p
    val y = path.y0 + (path.y1 - path.y0) * p +
        sin((p * PI).toDouble()).toFloat() * path.arc +
        sin((sec * 1.4f).toDouble()).toFloat() * 12f
    return Offset(x, y)
}

/**
 * Gently dims flying sprites to <= 0.18 alpha if they ever approach the Home clock/date zone
 * (x in 70..820, y in 165..450 in 1920x1080 stage coordinates) so digits stay crisp (#95).
 */
private fun clockAvoidanceAlpha(pos: Offset, halfW: Float, halfH: Float): Float {
    val left = 70f - halfW
    val right = 820f + halfW
    val top = 165f - halfH
    val bottom = 450f + halfH
    val dx = when {
        pos.x < left -> left - pos.x
        pos.x > right -> pos.x - right
        else -> 0f
    }
    val dy = when {
        pos.y < top -> top - pos.y
        pos.y > bottom -> pos.y - bottom
        else -> 0f
    }
    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
    val t = (dist / 80f).coerceIn(0f, 1f)
    return 0.18f + 0.82f * t
}

private fun DrawScope.drawFairyLightBulbs(
    geo: ChristmasStaticGeometry,
    sec: Float,
    isStill: Boolean,
    palette: HalftoneColors,
    inkAlpha: Float,
) {
    val bulbs = geo.fairyBulbs
    for (idx in bulbs.indices) {
        val pos = bulbs[idx]
        val twinkle = if (isStill) 0.72f else (0.45f + 0.45f * sin((sec * 2.1f + (idx + 1) * 1.3f).toDouble()).toFloat())
        val col = when (idx and 3) {
            0 -> palette.c3
            1 -> palette.c1
            2 -> palette.c2
            else -> palette.c3
        }
        val glowCenter = Offset(pos.x, pos.y + 4f)
        drawCircle(
            color = col.copy(alpha = 0.12f * twinkle * inkAlpha),
            radius = 13f,
            center = glowCenter,
        )
        drawCircle(
            color = col.copy(alpha = 0.22f * twinkle * inkAlpha),
            radius = 7.5f,
            center = glowCenter,
        )
        drawOval(
            color = col.copy(alpha = (0.45f + 0.35f * twinkle) * inkAlpha),
            topLeft = Offset(pos.x - 3.2f, pos.y - 0.6f),
            size = Size(6.4f, 9.2f),
        )
    }
}

private fun DrawScope.drawStaticWinterHorizon(
    geo: ChristmasStaticGeometry,
    palette: HalftoneColors,
) {
    drawPath(geo.hill1Path, color = palette.c4.copy(alpha = 0.09f))
    drawPath(geo.hill2Path, color = palette.c2.copy(alpha = 0.08f))

    // Cozy cottage with warm glowing windows
    val cx = 1468f
    val cBaseY = 992f
    val bodyCol = Color(colorMix(palette.c5.toArgb(), palette.ink.toArgb(), 0.55f))
    drawRect(
        color = bodyCol.copy(alpha = 0.24f),
        topLeft = Offset(cx + 62f, cBaseY - 82f),
        size = Size(14f, 30f),
    )
    drawRect(
        color = bodyCol.copy(alpha = 0.22f),
        topLeft = Offset(cx, cBaseY - 46f),
        size = Size(92f, 46f),
    )
    drawPath(geo.cottageRoofPath, color = bodyCol.copy(alpha = 0.22f))
    drawRect(color = palette.c3.copy(alpha = 0.52f), topLeft = Offset(cx + 16f, cBaseY - 32f), size = Size(16f, 16f))
    drawRect(color = palette.c3.copy(alpha = 0.52f), topLeft = Offset(cx + 56f, cBaseY - 32f), size = Size(16f, 16f))

    // Layered winter pine trees (cached paths)
    drawCachedPineTree(geo.pine1Path, 1785f, 968f, 192f, 94f, palette.c2, 0.24f)
    drawCachedPineTree(geo.pine2Path, 1692f, 986f, 148f, 76f, palette.c2, 0.19f)
    drawCachedPineTree(geo.pine3Path, 1860f, 996f, 122f, 64f, palette.c4, 0.16f)
    drawCachedPineTree(geo.pine4Path, 1590f, 1006f, 108f, 58f, palette.c2, 0.15f)

    // Snowman with holly red scarf & top hat
    val smX = 1624f
    val smY = 998f
    drawCircle(color = Color.White.copy(alpha = 0.34f), radius = 18f, center = Offset(smX, smY - 18f))
    drawCircle(color = palette.ink.copy(alpha = 0.28f), radius = 18f, center = Offset(smX, smY - 18f), style = Stroke(1.6f))
    drawCircle(color = Color.White.copy(alpha = 0.34f), radius = 12.5f, center = Offset(smX, smY - 44f))
    drawCircle(color = palette.ink.copy(alpha = 0.28f), radius = 12.5f, center = Offset(smX, smY - 44f), style = Stroke(1.6f))
    drawRect(color = palette.c1.copy(alpha = 0.45f), topLeft = Offset(smX - 12f, smY - 34f), size = Size(24f, 5f))
    drawRect(color = palette.c1.copy(alpha = 0.45f), topLeft = Offset(smX + 5f, smY - 34f), size = Size(5f, 14f))
    drawRect(color = palette.ink.copy(alpha = 0.32f), topLeft = Offset(smX - 12f, smY - 56f), size = Size(24f, 3f))
    drawRect(color = palette.ink.copy(alpha = 0.32f), topLeft = Offset(smX - 8f, smY - 69f), size = Size(16f, 13f))

    // Wrapped gift boxes tucked beneath the pines
    drawGiftBox(1664f, 956f, 44f, 34f, palette.c1, palette.c3, 0.30f)
    drawGiftBox(1716f, 964f, 34f, 28f, palette.c3, palette.c1, 0.28f)
    drawGiftBox(1758f, 958f, 40f, 32f, palette.c2, palette.c3, 0.28f)
}

private fun DrawScope.drawChimneySmoke(
    sec: Float,
    isStill: Boolean,
    palette: HalftoneColors,
    inkAlpha: Float,
) {
    val cx = 1468f
    val cBaseY = 992f
    for (i in 0 until 4) {
        val p = if (isStill) i * 0.25f else ((sec * 0.22f + i * 0.25f) % 1f)
        val sx = cx + 69f + sin((p * 6f + i).toDouble()).toFloat() * 10f + p * 16f
        val sy = cBaseY - 88f - p * 68f
        drawCircle(
            color = palette.c4.copy(alpha = (1f - p) * 0.16f * inkAlpha),
            radius = 5f + p * 10f,
            center = Offset(sx, sy),
        )
    }
}

private fun DrawScope.drawCachedPineTree(
    path: Path,
    cx: Float,
    baseY: Float,
    h: Float,
    w: Float,
    color: Color,
    alpha: Float,
) {
    val c = color.copy(alpha = alpha)
    drawPath(path, color = c)
    drawRect(color = c, topLeft = Offset(cx - w * 0.07f, baseY - h * 0.14f), size = Size(w * 0.14f, h * 0.14f))
}

private fun DrawScope.drawGiftBox(x: Float, y: Float, w: Float, h: Float, boxColor: Color, ribbonColor: Color, alpha: Float) {
    drawRoundRect(
        color = boxColor.copy(alpha = alpha),
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = CornerRadius(5f, 5f),
    )
    drawRect(color = ribbonColor.copy(alpha = alpha), topLeft = Offset(x + w * 0.43f, y), size = Size(w * 0.14f, h))
    drawRect(color = ribbonColor.copy(alpha = alpha), topLeft = Offset(x, y + h * 0.42f), size = Size(w, h * 0.15f))
    drawOval(
        color = ribbonColor.copy(alpha = alpha),
        topLeft = Offset(x + w * 0.24f, y - 9f),
        size = Size(w * 0.24f, 8f),
        style = Stroke(width = 2.6f),
    )
    drawOval(
        color = ribbonColor.copy(alpha = alpha),
        topLeft = Offset(x + w * 0.52f, y - 9f),
        size = Size(w * 0.24f, 8f),
        style = Stroke(width = 2.6f),
    )
}

private fun DrawScope.drawSantaSleigh(
    geo: ChristmasStaticGeometry,
    x: Float,
    y: Float,
    dir: Float,
    sec: Float,
    palette: HalftoneColors,
    inkAlpha: Float,
) {
    val sleighRed = palette.c1
    val darkTrim = Color(colorMix(palette.c5.toArgb(), palette.ink.toArgb(), 0.45f))
    val gold = palette.c3
    val white = Color(0xFFFFFAF2)

    translate(left = x, top = y) {
        scale(scaleX = if (dir < 0f) -1f else 1f, scaleY = 1f, pivot = Offset.Zero) {
            // Golden stardust trail behind sleigh
            for (i in 1..12) {
                val tx = -42f - i * 16f
                val ty = sin((sec * 3.2f + i * 0.85f).toDouble()).toFloat() * 9f + i * 0.5f
                drawFourPointStar(
                    center = Offset(tx, ty),
                    radius = 5.2f - i * 0.28f,
                    color = gold,
                    alpha = (0.52f - i * 0.04f).coerceAtLeast(0f) * inkAlpha,
                    rotationDeg = (sec + i) * 57f,
                    scratchPath = geo.scratchStarPath,
                )
            }

            // Golden sleigh runner & holly-red sleigh body
            drawPath(geo.santaRunnerPath, color = gold.copy(alpha = 0.52f * inkAlpha), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
            drawPath(geo.santaBodyPath, color = sleighRed.copy(alpha = 0.46f * inkAlpha))

            // Toy sack + red-suited Santa + beard + red hat with white trim
            drawCircle(color = palette.c5.copy(alpha = 0.40f * inkAlpha), radius = 11f, center = Offset(-19f, -7f))
            drawOval(color = sleighRed.copy(alpha = 0.64f * inkAlpha), topLeft = Offset(-8f, -17f), size = Size(20f, 22f))
            drawCircle(color = white.copy(alpha = 0.74f * inkAlpha), radius = 6.2f, center = Offset(6f, -13f))
            drawCircle(color = Color(0xFFF2D3B5).copy(alpha = 0.66f * inkAlpha), radius = 5.2f, center = Offset(4f, -17f))
            drawPath(geo.santaHatPath, color = sleighRed.copy(alpha = 0.72f * inkAlpha))
            drawRect(color = white.copy(alpha = 0.82f * inkAlpha), topLeft = Offset(-3f, -22f), size = Size(14f, 3.2f))
            drawCircle(color = white.copy(alpha = 0.82f * inkAlpha), radius = 2.8f, center = Offset(-10f, -28f))

            // Reins to 3 reindeer
            drawPath(geo.santaReinsPath, color = gold.copy(alpha = 0.36f * inkAlpha), style = Stroke(width = 1.5f))

            for (r in 0 until 3) {
                val rx = 68f + r * 46f
                val ry = -6f - r * 3f
                val bob = sin((sec * 5.4f + r * 1.4f).toDouble()).toFloat() * 3.8f
                drawReindeer(geo.reindeerNeckPath, rx, ry + bob, bob, darkTrim.copy(alpha = 0.38f * inkAlpha))
            }

            // Rudolph's warm pulsing red nose at the tip of the lead reindeer's snout (#92)
            val rBob = sin((sec * 5.4f + 2.8f).toDouble()).toFloat() * 3.8f
            val nosePulse = 0.72f + 0.28f * (0.5f + 0.5f * sin((sec * 3.2f).toDouble()).toFloat())
            val noseCenter = Offset(189.5f, -25.5f + rBob)
            drawCircle(color = sleighRed.copy(alpha = 0.18f * nosePulse * inkAlpha), radius = 7.2f, center = noseCenter)
            drawCircle(color = sleighRed.copy(alpha = 0.42f * nosePulse * inkAlpha), radius = 4.2f, center = noseCenter)
            drawCircle(color = sleighRed.copy(alpha = 0.92f * nosePulse * inkAlpha), radius = 2.4f, center = noseCenter)
        }
    }
}

private fun DrawScope.drawReindeer(neckPath: Path, x: Float, y: Float, bob: Float, color: Color) {
    translate(left = x, top = y) {
        drawOval(color = color, topLeft = Offset(-13.5f, -6.5f), size = Size(27f, 13f))
        drawPath(neckPath, color = color)
        // Forward-pointing head and snout (#92)
        rotate(degrees = 8f, pivot = Offset(19f, -14.5f)) {
            drawOval(color = color, topLeft = Offset(16f, -18f), size = Size(13.5f, 7.2f))
        }
        // Antlers rising from the back of the head
        drawLine(color, Offset(17.5f, -17f), Offset(14.5f, -26f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(color, Offset(16f, -21f), Offset(19.5f, -24f), strokeWidth = 1.5f, cap = StrokeCap.Round)
        drawLine(color, Offset(15.5f, -22f), Offset(11.5f, -24.5f), strokeWidth = 1.5f, cap = StrokeCap.Round)
        val swing = bob * 0.7f
        drawLine(color, Offset(-8f, 4f), Offset(-16f, 13f + swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(-4f, 5f), Offset(-10f, 14f - swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(7f, 4f), Offset(15f, 12f - swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(10f, 3f), Offset(18f, 9f + swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawAngel(
    geo: ChristmasStaticGeometry,
    x: Float,
    y: Float,
    dir: Float,
    sec: Float,
    palette: HalftoneColors,
    inkAlpha: Float,
): Offset {
    // Gentle gliding sway rather than rapid bird flapping (#91)
    val wingSwayDeg = sin((sec * 1.8f).toDouble()).toFloat() * 4.5f
    val gold = palette.c3
    val robe = Color(0xFFFCEFE4)
    val robeStroke = Color(colorMix(gold.toArgb(), palette.ink.toArgb(), 0.58f))
    val skin = Color(0xFFF4D1B0)

    translate(left = x, top = y) {
        scale(scaleX = if (dir < 0f) -1f else 1f, scaleY = 1f, pivot = Offset.Zero) {
            // Soft golden aura (layered circles, zero Brush allocation)
            val auraCenter = Offset(0f, -6f)
            drawCircle(color = gold.copy(alpha = 0.08f * inkAlpha), radius = 62f, center = auraCenter)
            drawCircle(color = gold.copy(alpha = 0.13f * inkAlpha), radius = 36f, center = auraCenter)

            // Raised scalloped back wing
            rotate(degrees = -6f + wingSwayDeg, pivot = Offset(-4f, -14f)) {
                drawPath(geo.angelBackWingPath, color = Color(0xFFFFFAF2).copy(alpha = 0.72f * inkAlpha))
                drawPath(geo.angelBackWingPath, color = gold.copy(alpha = 0.70f * inkAlpha), style = Stroke(1.8f))
            }

            // Golden halo slightly behind the head
            drawOval(
                color = gold.copy(alpha = 0.88f * inkAlpha),
                topLeft = Offset(-8.5f, -41f),
                size = Size(21f, 6.5f),
                style = Stroke(2.6f),
            )

            // Flowing golden hair behind/framing the head
            drawCircle(color = gold.copy(alpha = 0.80f * inkAlpha), radius = 9.2f, center = Offset(-2.5f, -24.5f))
            drawCircle(color = gold.copy(alpha = 0.75f * inkAlpha), radius = 6.5f, center = Offset(-7.5f, -18.5f))

            // Upright flared gown with clear contrast outline & golden sash
            drawPath(geo.angelGownPath, color = robe.copy(alpha = 0.88f * inkAlpha))
            drawPath(geo.angelGownPath, color = robeStroke.copy(alpha = 0.62f * inkAlpha), style = Stroke(2.0f))
            drawPath(geo.angelSashPath, color = gold.copy(alpha = 0.78f * inkAlpha), style = Stroke(2.6f, cap = StrokeCap.Round))

            // Larger, clear skin-tone head & face
            drawCircle(color = skin.copy(alpha = 0.92f * inkAlpha), radius = 9.2f, center = Offset(3f, -24.5f))
            drawCircle(color = robeStroke.copy(alpha = 0.42f * inkAlpha), radius = 9.2f, center = Offset(3f, -24.5f), style = Stroke(1.3f))
            drawCircle(color = palette.ink.copy(alpha = 0.65f * inkAlpha), radius = 1.2f, center = Offset(7.2f, -25.2f))

            // Raised scalloped front wing
            rotate(degrees = 2f - wingSwayDeg, pivot = Offset(-2f, -11f)) {
                drawPath(geo.angelFrontWingPath, color = Color(0xFFFFFAF2).copy(alpha = 0.84f * inkAlpha))
                drawPath(geo.angelFrontWingPath, color = gold.copy(alpha = 0.76f * inkAlpha), style = Stroke(1.8f))
            }

            // Outstretched sleeve, arm, and hand holding the golden magic wand
            drawLine(
                color = robe.copy(alpha = 0.90f * inkAlpha),
                start = Offset(5f, -11f),
                end = Offset(22f, -14.5f),
                strokeWidth = 6.2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = robeStroke.copy(alpha = 0.50f * inkAlpha),
                start = Offset(5f, -11f),
                end = Offset(22f, -14.5f),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round,
            )
            drawCircle(color = skin.copy(alpha = 0.92f * inkAlpha), radius = 3.2f, center = Offset(24f, -15f))

            // Golden magic wand + glowing star tip
            drawLine(
                color = gold.copy(alpha = 0.90f * inkAlpha),
                start = Offset(24f, -15f),
                end = Offset(42f, -23f),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
            )
            val tip = Offset(44f, -24f)
            drawCircle(color = gold.copy(alpha = 0.24f * inkAlpha), radius = 17f, center = tip)
            drawCircle(color = gold.copy(alpha = 0.46f * inkAlpha), radius = 10f, center = tip)
            drawFivePointStar(tip, 8.8f, gold, 0.94f * inkAlpha, geo.scratchStarPath)
        }
    }
    return Offset(x + if (dir < 0f) -44f else 44f, y - 24f)
}

internal fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
    rotationDeg: Float = 0f,
    scratchPath: Path? = null,
) {
    if (alpha <= 0.01f || radius <= 0.4f) return
    val path = scratchPath?.apply { reset() } ?: Path()
    val radRot = (rotationDeg * (PI / 180.0))
    val cosR = cos(radRot).toFloat()
    val sinR = sin(radRot).toFloat()
    for (i in 0 until 8) {
        val ux = FOUR_POINT_UNIT_X[i] * radius
        val uy = FOUR_POINT_UNIT_Y[i] * radius
        val px = center.x + ux * cosR - uy * sinR
        val py = center.y + ux * sinR + uy * cosR
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color = color.copy(alpha = alpha.coerceIn(0f, 1f)))
}

private fun DrawScope.drawFivePointStar(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
    scratchPath: Path,
) {
    if (alpha <= 0.01f) return
    scratchPath.reset()
    for (i in 0 until 10) {
        val px = center.x + FIVE_POINT_UNIT_X[i] * radius
        val py = center.y + FIVE_POINT_UNIT_Y[i] * radius
        if (i == 0) scratchPath.moveTo(px, py) else scratchPath.lineTo(px, py)
    }
    scratchPath.close()
    drawPath(scratchPath, color = color.copy(alpha = alpha.coerceIn(0f, 1f)))
}

private fun DrawScope.drawSnowflakeStar(center: Offset, radius: Float, color: Color, alpha: Float) {
    val stroke = maxOf(1.2f, radius * 0.24f)
    val c = color.copy(alpha = alpha.coerceIn(0f, 1f))
    val dx = radius * COS_60
    val dy = radius * SIN_60
    drawLine(c, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(c, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(c, Offset(center.x - dx, center.y + dy), Offset(center.x + dx, center.y - dy), strokeWidth = stroke, cap = StrokeCap.Round)
}
