package io.github.ranjandas.halftone.ui.wallpaper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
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

private val SANTA_FLIGHT_PATHS = listOf(
    FlightPath(-280f, 660f, 2220f, 180f, -110f, 1f),
    FlightPath(2220f, 540f, -280f, 260f, -90f, -1f),
    FlightPath(-280f, 250f, 2220f, 620f, -80f, 1f),
    FlightPath(-280f, 460f, 2220f, 420f, -120f, 1f),
)

private val ANGEL_FLIGHT_PATHS = listOf(
    FlightPath(2060f, 260f, -140f, 660f, -70f, -1f),
    FlightPath(-140f, 580f, 2060f, 240f, -85f, 1f),
    FlightPath(2060f, 620f, -140f, 380f, -95f, -1f),
    FlightPath(-140f, 360f, 2060f, 580f, -65f, 1f),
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
    val isStill = motionMode == MotionMode.STILL

    Canvas(modifier = modifier.fillMaxSize()) {
        val sx = size.width / 1920f
        val sy = size.height / 1080f
        val sec = if (isStill) 0f else elapsedSecProvider()
        val inkAlpha = inkAlphaProvider().coerceIn(0f, 1f)

        // Base snowy parchment paper
        drawRect(color = palette.paper)
        if (inkAlpha <= 0.01f) return@Canvas

        scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
            val hollyRed = palette.c1
            val pineGreen = palette.c2
            val warmGold = palette.c3
            val winterSlate = palette.c4
            val cinnamon = palette.c5

            // 1. Soft winter sky glow (warm candlelight by day, starry midnight navy at night)
            if (palette.isDark) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF0E1524).copy(alpha = 0.85f * inkAlpha),
                            0.65f to Color(0xFF1A2740).copy(alpha = 0.65f * inkAlpha),
                            1.0f to Color(0xFF23324D).copy(alpha = 0.45f * inkAlpha),
                        ),
                        startY = 0f,
                        endY = 1080f,
                    ),
                    size = Size(1920f, 1080f),
                )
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
            } else {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to warmGold.copy(alpha = 0.12f * inkAlpha),
                            0.55f to winterSlate.copy(alpha = 0.07f * inkAlpha),
                            1.0f to Color.Transparent,
                        ),
                        center = Offset(1320f, 240f),
                        radius = 860f,
                    ),
                    size = Size(1920f, 1080f),
                )
            }

            // 2. Twinkling warm fairy lights along upper bezel
            drawFairyLights(sec = sec, isStill = isStill, palette = palette, inkAlpha = inkAlpha)

            // 3. Soft snowy lower-right horizon + cozy cottage + snowman + pines + wrapped gift boxes
            drawWinterHorizon(
                sec = sec,
                isStill = isStill,
                palette = palette,
                inkAlpha = inkAlpha,
            )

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
                        brush = Brush.linearGradient(
                            colors = listOf(warmGold.copy(alpha = 0.72f * alpha), Color.Transparent),
                            start = Offset(x, y),
                            end = Offset(x - dx * 0.18f, y - dy * 0.18f),
                        ),
                        start = Offset(x, y),
                        end = Offset(x - dx * 0.18f, y - dy * 0.18f),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round,
                    )
                    drawFourPointStar(Offset(x, y), 8f, warmGold, 0.85f * alpha, sp * 340f)
                }
            }

            // 5. Full-screen red-suited Santa & reindeer sleigh + graceful golden-wand Angel
            if (isStill) {
                drawSantaSleigh(1040f, 440f, 1f, 0f, palette, inkAlpha)
                val wandTip = drawAngel(1320f, 610f, -1f, 0f, palette, inkAlpha)
                for (i in 0 until 6) {
                    drawFourPointStar(
                        center = Offset(wandTip.x - i * 16f, wandTip.y + i * 8f),
                        radius = 6f - i * 0.5f,
                        color = warmGold,
                        alpha = (0.55f - i * 0.07f) * inkAlpha,
                        rotationDeg = i * 28f,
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
                    drawSantaSleigh(pos.x, pos.y, path.dir, sec, palette, inkAlpha)
                }

                // Angel crosses every 31s (staggered, active for 13s) with frequent golden wand star sprinkles
                val angelCycle = 31f
                val angelPhase = (sec + 16f) % angelCycle
                val angelRunIdx = ((sec + 16f) / angelCycle).toInt()
                if (angelPhase < 13f) {
                    val p = angelPhase / 13f
                    val path = ANGEL_FLIGHT_PATHS[angelRunIdx % ANGEL_FLIGHT_PATHS.size]
                    val pos = evalFlightPath(path, p, sec)
                    drawAngel(pos.x, pos.y, path.dir, sec, palette, inkAlpha)

                    // Deterministic trailing golden star sprinkles emitted from the wand path
                    for (k in 1..14) {
                        val age = k * 0.14f
                        val prevP = (angelPhase - age) / 13f
                        if (prevP in 0f..1f) {
                            val prevPos = evalFlightPath(path, prevP, sec - age)
                            val wx = prevPos.x + (if (path.dir < 0f) -38f else 38f)
                            val wy = prevPos.y - 19f
                            val driftX = sin((sec * 2f + k * 1.9f).toDouble()).toFloat() * 14f
                            val driftY = age * 28f + (k % 3) * 6f
                            val life = (1f - age / 2.1f).coerceIn(0f, 1f)
                            drawFourPointStar(
                                center = Offset(wx + driftX, wy + driftY),
                                radius = (4.2f + (k % 3) * 1.6f) * (0.5f + 0.5f * life),
                                color = warmGold,
                                alpha = life * 0.78f * inkAlpha,
                                rotationDeg = sec * 90f + k * 37f,
                            )
                        }
                    }
                }
            }

            // 6. Gently falling halftone snowflakes
            val snowColors = listOf(winterSlate, warmGold, pineGreen)
            for (f in flakes) {
                val y = ((f.y0 + sec * f.speed) % 1120f) - 20f
                val x = f.x0 + sin((sec * f.swayFreq + f.phase).toDouble()).toFloat() * f.swayAmp
                val col = snowColors[f.colorIdx]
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

private fun evalFlightPath(path: FlightPath, p: Float, sec: Float): Offset {
    val x = path.x0 + (path.x1 - path.x0) * p
    val y = path.y0 + (path.y1 - path.y0) * p +
        sin((p * PI).toDouble()).toFloat() * path.arc +
        sin((sec * 1.4f).toDouble()).toFloat() * 12f
    return Offset(x, y)
}

private fun DrawScope.drawFairyLights(
    sec: Float,
    isStill: Boolean,
    palette: HalftoneColors,
    inkAlpha: Float,
) {
    val swags = 6
    val w = 1920f / swags
    val bulbColors = listOf(palette.c3, palette.c1, palette.c2, palette.c3)
    val wireColor = palette.ink.copy(alpha = 0.22f * inkAlpha)

    for (s in 0 until swags) {
        val x0 = s * w
        val x1 = (s + 1) * w
        val xm = x0 + w * 0.5f
        val wire = Path().apply {
            moveTo(x0, 2f)
            quadraticTo(xm, 24f, x1, 2f)
        }
        drawPath(wire, color = wireColor, style = Stroke(width = 1.6f))

        for (b in 1..5) {
            val u = b / 6f
            val inv = 1f - u
            val bx = inv * inv * x0 + 2f * inv * u * xm + u * u * x1
            val by = inv * inv * 2f + 2f * inv * u * 24f + u * u * 2f
            val idx = s * 5 + b
            val twinkle = if (isStill) 0.72f else (0.45f + 0.45f * sin((sec * 2.1f + idx * 1.3f).toDouble()).toFloat())
            val col = bulbColors[idx % bulbColors.size]
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(col.copy(alpha = 0.34f * twinkle * inkAlpha), Color.Transparent),
                    center = Offset(bx, by + 4f),
                    radius = 14f,
                ),
                radius = 14f,
                center = Offset(bx, by + 4f),
            )
            drawOval(
                color = col.copy(alpha = (0.45f + 0.35f * twinkle) * inkAlpha),
                topLeft = Offset(bx - 3.2f, by - 0.6f),
                size = Size(6.4f, 9.2f),
            )
        }
    }
}

private fun DrawScope.drawWinterHorizon(
    sec: Float,
    isStill: Boolean,
    palette: HalftoneColors,
    inkAlpha: Float,
) {
    val hill1 = Path().apply {
        moveTo(920f, 1080f)
        quadraticTo(1360f, 825f, 1920f, 910f)
        lineTo(1920f, 1080f)
        close()
    }
    drawPath(hill1, color = palette.c4.copy(alpha = 0.09f * inkAlpha))

    val hill2 = Path().apply {
        moveTo(1180f, 1080f)
        quadraticTo(1560f, 880f, 1920f, 960f)
        lineTo(1920f, 1080f)
        close()
    }
    drawPath(hill2, color = palette.c2.copy(alpha = 0.08f * inkAlpha))

    // Cozy cottage with warm glowing windows & rising chimney smoke
    val cx = 1468f
    val cBaseY = 992f
    val bodyCol = Color(colorMix(palette.c5.toArgb(), palette.ink.toArgb(), 0.55f))
    drawRect(
        color = bodyCol.copy(alpha = 0.24f * inkAlpha),
        topLeft = Offset(cx + 62f, cBaseY - 82f),
        size = Size(14f, 30f),
    )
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
    drawRect(
        color = bodyCol.copy(alpha = 0.22f * inkAlpha),
        topLeft = Offset(cx, cBaseY - 46f),
        size = Size(92f, 46f),
    )
    val roof = Path().apply {
        moveTo(cx - 10f, cBaseY - 44f)
        lineTo(cx + 46f, cBaseY - 84f)
        lineTo(cx + 102f, cBaseY - 44f)
        close()
    }
    drawPath(roof, color = bodyCol.copy(alpha = 0.22f * inkAlpha))
    drawRect(color = palette.c3.copy(alpha = 0.52f * inkAlpha), topLeft = Offset(cx + 16f, cBaseY - 32f), size = Size(16f, 16f))
    drawRect(color = palette.c3.copy(alpha = 0.52f * inkAlpha), topLeft = Offset(cx + 56f, cBaseY - 32f), size = Size(16f, 16f))

    // Layered winter pine trees
    drawPineTree(1785f, 968f, 192f, 94f, palette.c2, 0.24f * inkAlpha)
    drawPineTree(1692f, 986f, 148f, 76f, palette.c2, 0.19f * inkAlpha)
    drawPineTree(1860f, 996f, 122f, 64f, palette.c4, 0.16f * inkAlpha)
    drawPineTree(1590f, 1006f, 108f, 58f, palette.c2, 0.15f * inkAlpha)

    // Snowman with holly red scarf & top hat
    val smX = 1624f
    val smY = 998f
    drawCircle(color = Color.White.copy(alpha = 0.34f * inkAlpha), radius = 18f, center = Offset(smX, smY - 18f))
    drawCircle(color = palette.ink.copy(alpha = 0.28f * inkAlpha), radius = 18f, center = Offset(smX, smY - 18f), style = Stroke(1.6f))
    drawCircle(color = Color.White.copy(alpha = 0.34f * inkAlpha), radius = 12.5f, center = Offset(smX, smY - 44f))
    drawCircle(color = palette.ink.copy(alpha = 0.28f * inkAlpha), radius = 12.5f, center = Offset(smX, smY - 44f), style = Stroke(1.6f))
    drawRect(color = palette.c1.copy(alpha = 0.45f * inkAlpha), topLeft = Offset(smX - 12f, smY - 34f), size = Size(24f, 5f))
    drawRect(color = palette.c1.copy(alpha = 0.45f * inkAlpha), topLeft = Offset(smX + 5f, smY - 34f), size = Size(5f, 14f))
    drawRect(color = palette.ink.copy(alpha = 0.32f * inkAlpha), topLeft = Offset(smX - 12f, smY - 56f), size = Size(24f, 3f))
    drawRect(color = palette.ink.copy(alpha = 0.32f * inkAlpha), topLeft = Offset(smX - 8f, smY - 69f), size = Size(16f, 13f))

    // Wrapped gift boxes tucked beneath the pines
    drawGiftBox(1664f, 956f, 44f, 34f, palette.c1, palette.c3, 0.30f * inkAlpha)
    drawGiftBox(1716f, 964f, 34f, 28f, palette.c3, palette.c1, 0.28f * inkAlpha)
    drawGiftBox(1758f, 958f, 40f, 32f, palette.c2, palette.c3, 0.28f * inkAlpha)
}

private fun DrawScope.drawPineTree(cx: Float, baseY: Float, h: Float, w: Float, color: Color, alpha: Float) {
    val c = color.copy(alpha = alpha)
    for (tier in 0 until 3) {
        val ty = baseY - h * (0.35f + tier * 0.28f)
        val tw = w * (1f - tier * 0.22f)
        val th = h * 0.42f
        val tri = Path().apply {
            moveTo(cx, ty - th)
            lineTo(cx - tw * 0.5f, ty)
            lineTo(cx + tw * 0.5f, ty)
            close()
        }
        drawPath(tri, color = c)
    }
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
                )
            }

            // Golden sleigh runner
            val runner = Path().apply {
                moveTo(-36f, 17f)
                quadraticTo(0f, 23f, 34f, 17f)
                quadraticTo(44f, 15f, 46f, 4f)
            }
            drawPath(runner, color = gold.copy(alpha = 0.52f * inkAlpha), style = Stroke(width = 3.2f, cap = StrokeCap.Round))

            // Holly-red sleigh body
            val body = Path().apply {
                moveTo(-32f, 13f)
                lineTo(-36f, -9f)
                quadraticTo(-18f, -6f, -8f, 2f)
                lineTo(22f, 2f)
                quadraticTo(30f, -5f, 32f, 13f)
                close()
            }
            drawPath(body, color = sleighRed.copy(alpha = 0.46f * inkAlpha))

            // Toy sack + red-suited Santa + beard + red hat with white trim
            drawCircle(color = palette.c5.copy(alpha = 0.40f * inkAlpha), radius = 11f, center = Offset(-19f, -7f))
            drawOval(color = sleighRed.copy(alpha = 0.64f * inkAlpha), topLeft = Offset(-8f, -17f), size = Size(20f, 22f))
            drawCircle(color = white.copy(alpha = 0.74f * inkAlpha), radius = 6.2f, center = Offset(6f, -13f))
            drawCircle(color = Color(0xFFF2D3B5).copy(alpha = 0.66f * inkAlpha), radius = 5.2f, center = Offset(4f, -17f))
            val hat = Path().apply {
                moveTo(-2f, -20f)
                quadraticTo(3f, -34f, -10f, -28f)
                lineTo(10f, -20f)
                close()
            }
            drawPath(hat, color = sleighRed.copy(alpha = 0.72f * inkAlpha))
            drawRect(color = white.copy(alpha = 0.82f * inkAlpha), topLeft = Offset(-3f, -22f), size = Size(14f, 3.2f))
            drawCircle(color = white.copy(alpha = 0.82f * inkAlpha), radius = 2.8f, center = Offset(-10f, -28f))

            // Reins to 3 reindeer
            val reins = Path().apply {
                moveTo(11f, -9f)
                quadraticTo(60f, 2f, 168f, -8f)
            }
            drawPath(reins, color = gold.copy(alpha = 0.36f * inkAlpha), style = Stroke(width = 1.5f))

            for (r in 0 until 3) {
                val rx = 68f + r * 46f
                val ry = -6f - r * 3f
                val bob = sin((sec * 5.4f + r * 1.4f).toDouble()).toFloat() * 3.8f
                drawReindeer(rx, ry + bob, bob, darkTrim.copy(alpha = 0.38f * inkAlpha))
            }

            // Rudolph's warm glowing red nose
            val rBob = sin((sec * 5.4f + 2.8f).toDouble()).toFloat() * 3.8f
            val noseCenter = Offset(183f, -22f + rBob)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(sleighRed.copy(alpha = 0.78f * inkAlpha), Color.Transparent),
                    center = noseCenter,
                    radius = 10f,
                ),
                radius = 10f,
                center = noseCenter,
            )
            drawCircle(color = sleighRed.copy(alpha = 0.85f * inkAlpha), radius = 2.8f, center = noseCenter)
        }
    }
}

private fun DrawScope.drawReindeer(x: Float, y: Float, bob: Float, color: Color) {
    translate(left = x, top = y) {
        drawOval(color = color, topLeft = Offset(-13.5f, -6.5f), size = Size(27f, 13f))
        val neck = Path().apply {
            moveTo(9f, -3f)
            lineTo(17f, -14f)
            lineTo(24f, -12f)
            lineTo(14f, 1f)
            close()
        }
        drawPath(neck, color = color)
        drawLine(color, Offset(17f, -14f), Offset(15f, -23f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(color, Offset(16f, -18f), Offset(20f, -21f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(color, Offset(16f, -19f), Offset(12f, -21f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        val swing = bob * 0.7f
        drawLine(color, Offset(-8f, 4f), Offset(-16f, 13f + swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(-4f, 5f), Offset(-10f, 14f - swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(7f, 4f), Offset(15f, 12f - swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(10f, 3f), Offset(18f, 9f + swing), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawAngel(
    x: Float,
    y: Float,
    dir: Float,
    sec: Float,
    palette: HalftoneColors,
    inkAlpha: Float,
): Offset {
    val wingFlapDeg = sin((sec * 4.2f).toDouble()).toFloat() * 14f
    val gold = palette.c3
    val robe = Color(0xFFFFFAF0)
    val robeStroke = Color(colorMix(gold.toArgb(), palette.ink.toArgb(), 0.55f))

    translate(left = x, top = y) {
        scale(scaleX = if (dir < 0f) -1f else 1f, scaleY = 1f, pivot = Offset.Zero) {
            // Soft golden aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.22f * inkAlpha), Color.Transparent),
                    center = Offset(4f, -6f),
                    radius = 62f,
                ),
                radius = 62f,
                center = Offset(4f, -6f),
            )

            // Back wing
            rotate(degrees = -20f + wingFlapDeg, pivot = Offset(-6f, -10f)) {
                val backWing = Path().apply {
                    moveTo(-6f, -10f)
                    cubicTo(-24f, -32f, -46f, -24f, -40f, -6f)
                    cubicTo(-30f, 0f, -16f, -2f, -6f, -6f)
                    close()
                }
                drawPath(backWing, color = robe.copy(alpha = 0.58f * inkAlpha))
                drawPath(backWing, color = gold.copy(alpha = 0.55f * inkAlpha), style = Stroke(1.6f))
            }

            // Flowing graceful gown
            val gown = Path().apply {
                moveTo(2f, -10f)
                cubicTo(-10f, 0f, -26f, 12f, -38f, 16f)
                quadraticTo(-14f, 24f, 8f, 12f)
                quadraticTo(14f, 2f, 8f, -10f)
                close()
            }
            drawPath(gown, color = robe.copy(alpha = 0.68f * inkAlpha))
            drawPath(gown, color = robeStroke.copy(alpha = 0.45f * inkAlpha), style = Stroke(1.6f))

            // Golden sash + head + curls + glowing halo
            val sash = Path().apply {
                moveTo(-4f, 0f)
                quadraticTo(4f, 3f, 10f, 0f)
            }
            drawPath(sash, color = gold.copy(alpha = 0.62f * inkAlpha), style = Stroke(2.4f, cap = StrokeCap.Round))
            drawCircle(color = Color(0xFFF3D7BC).copy(alpha = 0.72f * inkAlpha), radius = 7f, center = Offset(6f, -18f))
            drawCircle(color = gold.copy(alpha = 0.55f * inkAlpha), radius = 5.5f, center = Offset(2f, -20f))
            drawOval(
                color = gold.copy(alpha = 0.78f * inkAlpha),
                topLeft = Offset(-4.5f, -32.2f),
                size = Size(19f, 6.4f),
                style = Stroke(2.4f),
            )

            // Front wing
            rotate(degrees = -9f - wingFlapDeg, pivot = Offset(-3f, -6f)) {
                val frontWing = Path().apply {
                    moveTo(-3f, -6f)
                    cubicTo(-23f, -24f, -45f, -14f, -35f, 4f)
                    cubicTo(-23f, 8f, -11f, 4f, -3f, -1f)
                    close()
                }
                drawPath(frontWing, color = robe.copy(alpha = 0.70f * inkAlpha))
                drawPath(frontWing, color = gold.copy(alpha = 0.65f * inkAlpha), style = Stroke(1.6f))
            }

            // Golden magic wand + glowing star tip
            drawLine(
                color = gold.copy(alpha = 0.85f * inkAlpha),
                start = Offset(12f, -8f),
                end = Offset(36f, -18f),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
            )
            val tip = Offset(38f, -19f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.78f * inkAlpha), Color.Transparent),
                    center = tip,
                    radius = 18f,
                ),
                radius = 18f,
                center = tip,
            )
            drawFivePointStar(tip, 8.5f, gold, 0.92f * inkAlpha)
        }
    }
    return Offset(x + if (dir < 0f) -38f else 38f, y - 19f)
}

internal fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
    rotationDeg: Float = 0f,
) {
    if (alpha <= 0.01f || radius <= 0.4f) return
    rotate(degrees = rotationDeg, pivot = center) {
        val path = Path()
        for (i in 0 until 8) {
            val rad = if (i % 2 == 0) radius else radius * 0.34f
            val a = i * (PI / 4.0)
            val px = center.x + (cos(a) * rad).toFloat()
            val py = center.y + (sin(a) * rad).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        drawPath(path, color = color.copy(alpha = alpha.coerceIn(0f, 1f)))
    }
}

private fun DrawScope.drawFivePointStar(center: Offset, radius: Float, color: Color, alpha: Float) {
    if (alpha <= 0.01f) return
    val path = Path()
    for (i in 0 until 10) {
        val rad = if (i % 2 == 0) radius else radius * 0.44f
        val a = -PI / 2.0 + i * (PI / 5.0)
        val px = center.x + (cos(a) * rad).toFloat()
        val py = center.y + (sin(a) * rad).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color = color.copy(alpha = alpha.coerceIn(0f, 1f)))
}

private fun DrawScope.drawSnowflakeStar(center: Offset, radius: Float, color: Color, alpha: Float) {
    val stroke = maxOf(1.2f, radius * 0.24f)
    val c = color.copy(alpha = alpha.coerceIn(0f, 1f))
    for (k in 0 until 3) {
        rotate(degrees = k * 60f, pivot = center) {
            drawLine(
                color = c,
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
