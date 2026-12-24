package io.github.ranjandas.halftone.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import io.github.ranjandas.halftone.ui.wallpaper.drawFourPointStar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

internal data class ElfLedge(
    val id: String,
    val left: Float,
    val right: Float,
    val top: Float,
    val anchorLeft: Float = left,
)

internal enum class ElfState {
    SIT,
    WALK,
    FALL,
    LAND,
}

internal data class ElfAgent(
    val name: String,
    val coatIdx: Int,
    val hatIdx: Int,
    var cardId: String = "",
    var x: Float = 0f,
    var y: Float = 0f,
    var localOffsetX: Float = 0f,
    var state: ElfState = ElfState.SIT,
    var stateTimer: Float = 60f,
    var dir: Float = 1f,
    val walkSpeed: Float = 66f,
    var edgeX: Float = 0f,
    var targetCardId: String = "",
    var targetLocalOffsetX: Float = 0f,
    var arcStartX: Float = 0f,
    var arcStartY: Float = 0f,
    var arcEndX: Float = 0f,
    var arcEndY: Float = 0f,
    var arcPeakY: Float = 0f,
    var arcDur: Float = 1f,
    var arcT: Float = 0f,
    var tumbleDir: Float = 1f,
    val waveOffset: Float = 0f,
)

internal data class SparkleParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var life: Float,
    val isStar: Boolean,
    val color: Color,
    val gravity: Float,
)

/**
 * Pure Kotlin state machine for two calm roaming Christmas elves (~1 movement per minute)
 * and subtle snow-puff / focus-sparkle particles.
 */
internal class ChristmasElfEngine(
    private val random: Random = Random(20261225),
) {
    companion object {
        const val MIN_REST_SEC = 52f
        const val MAX_REST_SEC = 74f
    }

    val elves: List<ElfAgent> = listOf(
        ElfAgent(
            name = "Pip",
            coatIdx = 1, // pine green coat, holly red hat
            hatIdx = 0,
            stateTimer = 42f,
            dir = 1f,
            walkSpeed = 68f,
            waveOffset = 0f,
        ),
        ElfAgent(
            name = "Holly",
            coatIdx = 0, // holly red coat, pine green hat
            hatIdx = 1,
            stateTimer = 86f,
            dir = -1f,
            walkSpeed = 62f,
            waveOffset = 2.1f,
        ),
    )

    val particles: MutableList<SparkleParticle> = mutableListOf()
    var particlesActive by mutableStateOf(false)
        private set

    private var initialized = false

    fun syncLedges(ledges: List<ElfLedge>) {
        if (ledges.isEmpty()) return
        if (!initialized) {
            initialized = true
            val first = ledges.first()
            val second = ledges.getOrNull(2) ?: ledges.last()
            placeOnLedge(elves[0], first, preferRight = true)
            if (ledges.size >= 2) {
                placeOnLedge(elves[1], second, preferRight = false)
            } else {
                placeOnLedge(elves[1], first, preferRight = false)
            }
            return
        }
        val byId = ledges.associateBy { it.id }
        for (elf in elves) {
            if (elf.state == ElfState.FALL) {
                val target = byId[elf.targetCardId] ?: findNearestLedge(elf, ledges, elf.arcEndX).also { nearest ->
                    elf.targetCardId = nearest.id
                    val midX = (nearest.left + nearest.right) * 0.5f
                    elf.targetLocalOffsetX = midX - nearest.anchorLeft
                }
                elf.arcEndX = (target.anchorLeft + elf.targetLocalOffsetX).coerceIn(target.left, target.right)
                elf.arcEndY = target.top
                continue
            }
            val cur = byId[elf.cardId]
            if (cur == null) {
                val nearest = findNearestLedge(elf, ledges, elf.x)
                placeOnLedge(elf, nearest, preferRight = elf === elves[0])
            } else {
                elf.y = cur.top
                when (elf.state) {
                    ElfState.SIT, ElfState.LAND -> {
                        elf.x = (cur.anchorLeft + elf.localOffsetX).coerceIn(cur.left, cur.right)
                    }
                    ElfState.WALK -> {
                        elf.x = cur.anchorLeft + elf.localOffsetX
                        elf.edgeX = if (elf.dir > 0f) cur.right + 8f else cur.left - 8f
                    }
                    ElfState.FALL -> Unit
                }
            }
        }
    }

    private fun findNearestLedge(elf: ElfAgent, ledges: List<ElfLedge>, refX: Float): ElfLedge {
        val occupied = elves.filter { it !== elf }.map { it.cardId }.toSet()
        val candidates = ledges.filter { it.id !in occupied }.ifEmpty { ledges }
        return candidates.minByOrNull { abs((it.left + it.right) * 0.5f - refX) } ?: ledges.first()
    }

    private fun placeOnLedge(elf: ElfAgent, ledge: ElfLedge, preferRight: Boolean) {
        elf.cardId = ledge.id
        elf.state = ElfState.SIT
        val span = (ledge.right - ledge.left).coerceAtLeast(1f)
        elf.x = if (preferRight) ledge.right - minOf(28f, span * 0.25f) else ledge.left + minOf(32f, span * 0.25f)
        elf.localOffsetX = elf.x - ledge.anchorLeft
        elf.y = ledge.top
    }

    fun step(
        dt: Float,
        ledges: List<ElfLedge>,
        isStill: Boolean,
        goldColor: Color,
        stepParticlesToo: Boolean = true,
    ) {
        if (ledges.isEmpty()) return
        syncLedges(ledges)
        if (isStill) return

        val byId = ledges.associateBy { it.id }
        for (elf in elves) {
            if (elf.state == ElfState.FALL) {
                elf.arcT += dt / elf.arcDur
                if (elf.arcT >= 1f) {
                    elf.cardId = elf.targetCardId
                    val landed = byId[elf.targetCardId]
                    if (landed != null) {
                        elf.x = (landed.anchorLeft + elf.targetLocalOffsetX).coerceIn(landed.left, landed.right)
                        elf.y = landed.top
                        elf.localOffsetX = elf.x - landed.anchorLeft
                    } else {
                        elf.x = elf.arcEndX
                        elf.y = elf.arcEndY
                    }
                    elf.state = ElfState.LAND
                    elf.stateTimer = 0.42f
                    spawnSnowPuff(elf.x, elf.y, 9, goldColor)
                } else {
                    val u = elf.arcT
                    val inv = 1f - u
                    val midX = (elf.arcStartX + elf.arcEndX) * 0.5f
                    elf.x = inv * inv * elf.arcStartX + 2f * inv * u * midX + u * u * elf.arcEndX
                    elf.y = inv * inv * elf.arcStartY + 2f * inv * u * elf.arcPeakY + u * u * elf.arcEndY
                }
                continue
            }
            val cur = byId[elf.cardId] ?: continue
            when (elf.state) {
                ElfState.SIT -> {
                    elf.y = cur.top
                    elf.x = (cur.anchorLeft + elf.localOffsetX).coerceIn(cur.left, cur.right)
                    elf.stateTimer -= dt
                    if (elf.stateTimer <= 0f) {
                        beginWalk(elf, cur, ledges)
                    }
                }
                ElfState.WALK -> {
                    elf.y = cur.top
                    elf.localOffsetX += elf.dir * elf.walkSpeed * dt
                    elf.x = cur.anchorLeft + elf.localOffsetX
                    elf.edgeX = if (elf.dir > 0f) cur.right + 8f else cur.left - 8f
                    val reachedEdge = if (elf.dir > 0f) elf.x >= elf.edgeX else elf.x <= elf.edgeX
                    if (reachedEdge) {
                        val target = byId[elf.targetCardId] ?: cur
                        val inset = minOf(24f, (target.right - target.left) * 0.25f)
                        val landX = target.left + inset + random.nextFloat() * max(1f, target.right - target.left - inset * 2f)
                        elf.targetCardId = target.id
                        elf.targetLocalOffsetX = landX - target.anchorLeft
                        elf.arcStartX = elf.x
                        elf.arcStartY = elf.y
                        elf.arcEndX = landX
                        elf.arcEndY = target.top
                        val dist = hypot((elf.arcEndX - elf.arcStartX).toDouble(), (elf.arcEndY - elf.arcStartY).toDouble()).toFloat()
                        elf.arcDur = (dist / 360f).coerceIn(0.75f, 1.35f)
                        elf.arcT = 0f
                        val goingDown = elf.arcEndY > elf.arcStartY + 20f
                        elf.arcPeakY = minOf(elf.arcStartY, elf.arcEndY) - if (goingDown) 36f else 88f
                        elf.tumbleDir = elf.dir
                        elf.state = ElfState.FALL
                        spawnSnowPuff(elf.x, elf.y, 5, goldColor)
                    }
                }
                ElfState.FALL -> Unit
                ElfState.LAND -> {
                    elf.y = cur.top
                    elf.x = (cur.anchorLeft + elf.localOffsetX).coerceIn(cur.left, cur.right)
                    elf.stateTimer -= dt
                    if (elf.stateTimer <= 0f) {
                        elf.state = ElfState.SIT
                        elf.stateTimer = MIN_REST_SEC + random.nextFloat() * (MAX_REST_SEC - MIN_REST_SEC)
                    }
                }
            }
        }

        if (stepParticlesToo) {
            stepParticles(dt)
        }
    }

    fun stepParticles(dt: Float) {
        val iter = particles.listIterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += p.gravity * dt
            p.life -= 1.35f * dt
            if (p.life <= 0f) {
                iter.remove()
            }
        }
        if (particles.isEmpty()) {
            particlesActive = false
        }
    }

    fun clearParticles() {
        particles.clear()
        particlesActive = false
    }

    private fun beginWalk(elf: ElfAgent, cur: ElfLedge, ledges: List<ElfLedge>) {
        val occupied = elves.filter { it !== elf }.map { it.cardId }.toSet()
        val candidates = ledges.filter { it.id != elf.cardId && it.id !in occupied }
        val target = if (candidates.isNotEmpty()) {
            candidates[random.nextInt(candidates.size)]
        } else {
            ledges.firstOrNull { it.id != elf.cardId } ?: cur
        }
        elf.targetCardId = target.id
        val targetMidX = (target.left + target.right) * 0.5f
        elf.dir = if (targetMidX >= elf.x) 1f else -1f
        elf.edgeX = if (elf.dir > 0f) cur.right + 8f else cur.left - 8f
        elf.state = ElfState.WALK
        elf.stateTimer = 0f
    }

    private fun spawnSnowPuff(x: Float, y: Float, count: Int, goldColor: Color) {
        repeat(count) { i ->
            val ang = -PI.toFloat() * (0.1f + random.nextFloat() * 0.8f)
            val spd = 28f + random.nextFloat() * 62f
            particles += SparkleParticle(
                x = x + (random.nextFloat() - 0.5f) * 18f,
                y = y - 2f,
                vx = cos(ang.toDouble()).toFloat() * spd,
                vy = sin(ang.toDouble()).toFloat() * spd - 15f,
                radius = 2.8f + random.nextFloat() * 3.8f,
                life = 1f,
                isStar = (i % 3) == 0,
                color = if ((i % 3) == 0) goldColor else Color.White,
                gravity = 120f,
            )
        }
        particlesActive = true
    }

    fun emitFocusSparkles(centerX: Float, topY: Float, width: Float, goldColor: Color, redColor: Color) {
        repeat(6) { i ->
            particles += SparkleParticle(
                x = centerX + (random.nextFloat() - 0.5f) * width * 0.7f,
                y = topY + (random.nextFloat() - 0.3f) * 24f,
                vx = (random.nextFloat() - 0.5f) * 26f,
                vy = -24f - random.nextFloat() * 28f,
                radius = 4f + random.nextFloat() * 4.5f,
                life = 1f,
                isStar = true,
                color = if ((i % 2) == 0) goldColor else redColor,
                gravity = 28f,
            )
        }
        particlesActive = true
    }
}

@Composable
internal fun ChristmasHomeEffectsOverlay(
    engine: ChristmasElfEngine,
    ledgesProvider: () -> List<ElfLedge>,
    motionMode: MotionMode,
    pauseAnimation: Boolean = false,
    ledgeRevisionProvider: () -> Int = { 0 },
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val isStill = motionMode == MotionMode.STILL
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var particleFrameTick by remember { mutableIntStateOf(0) }

    // Elf roaming loop
    LaunchedEffect(isStill, pauseAnimation) {
        if (isStill) {
            engine.syncLedges(ledgesProvider())
            return@LaunchedEffect
        }
        if (pauseAnimation) return@LaunchedEffect
        val baseElapsedSec = elapsedSec
        val startNanos = withFrameNanos { it }
        var lastNanos = startNanos
        while (true) {
            val nowNanos = System.nanoTime()
            val dt = ((nowNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.06f)
            lastNanos = nowNanos
            elapsedSec = baseElapsedSec + ((nowNanos - startNanos) / 1_000_000_000.0).toFloat()
            engine.step(dt, ledgesProvider(), isStill = false, goldColor = palette.c3, stepParticlesToo = false)
            delay(33L)
        }
    }

    // #116: Dedicated 60 fps particle loop so focus star sprinkles animate immediately and smoothly
    LaunchedEffect(isStill, engine.particlesActive) {
        if (isStill) {
            engine.clearParticles()
            return@LaunchedEffect
        }
        if (!engine.particlesActive) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (engine.particles.isNotEmpty()) {
            val frameNanos = withFrameNanos { it }
            val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
            lastNanos = frameNanos
            engine.stepParticles(dt)
            particleFrameTick++
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read ledgeRevisionProvider so tile scroll/reorder frames immediately redraw & sync elves at 60 fps.
        @Suppress("UNUSED_VARIABLE")
        val ledgeRev = ledgeRevisionProvider()
        val ledges = ledgesProvider()
        if (ledges.isEmpty()) return@Canvas
        engine.syncLedges(ledges)

        // Read particleFrameTick so Compose redraws smoothly on every 60 fps sparkle frame
        @Suppress("UNUSED_VARIABLE")
        val frameTick = particleFrameTick
        val sec = if (isStill) 0f else elapsedSec
        val unit = density // 1.dp == stage scale px

        for (elf in engine.elves) {
            if (elf.cardId.isNotEmpty()) {
                drawElfOnCanvas(elf, sec, isStill, unit, palette)
            }
        }

        for (p in engine.particles) {
            if (p.isStar) {
                drawFourPointStar(
                    center = Offset(p.x, p.y),
                    radius = p.radius * unit,
                    color = p.color,
                    alpha = p.life * 0.85f,
                    rotationDeg = p.life * 220f,
                )
            } else {
                drawCircle(
                    color = p.color.copy(alpha = (p.life * 0.75f).coerceIn(0f, 1f)),
                    radius = p.radius * unit,
                    center = Offset(p.x, p.y),
                )
            }
        }
    }
}

private fun DrawScope.drawElfOnCanvas(
    elf: ElfAgent,
    sec: Float,
    isStill: Boolean,
    unit: Float,
    palette: HalftoneColors,
) {
    val coat = palette.processColor(elf.coatIdx)
    val hat = palette.processColor(elf.hatIdx)
    val trim = palette.paper
    val gold = palette.c3
    val ink = palette.ink
    val skin = Color(0xFFF1D4B8)

    translate(left = elf.x, top = elf.y) {
        scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
            if (elf.state != ElfState.FALL) {
                drawOval(
                    color = ink.copy(alpha = 0.16f),
                    topLeft = Offset(-16f, -2f),
                    size = Size(32f, 8f),
                )
            }

            val rotDeg = if (elf.state == ElfState.FALL) elf.tumbleDir * elf.arcT * 360f else 0f
            val scaleX = if (elf.state == ElfState.LAND) {
                1f + sin((elf.stateTimer / 0.42f) * PI.toFloat()) * 0.16f
            } else {
                1f
            }
            val scaleY = if (elf.state == ElfState.LAND) {
                1f - sin((elf.stateTimer / 0.42f) * PI.toFloat()) * 0.16f
            } else {
                1f
            }
            val bobY = if (elf.state == ElfState.WALK) {
                -abs(sin((sec * 11f + elf.waveOffset).toDouble()).toFloat()) * 4f
            } else {
                0f
            }

            translate(top = bobY) {
                rotate(degrees = rotDeg, pivot = Offset(0f, -24f)) {
                    scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero) {
                        when (elf.state) {
                            ElfState.SIT, ElfState.LAND -> {
                                val legSwing = if (isStill) 0f else sin((sec * 2.6f + elf.waveOffset).toDouble()).toFloat() * 2.5f
                                drawRoundRect(trim, Offset(-10f, -2f), Size(7f, 13f + legSwing * 0.3f), CornerRadius(3f))
                                drawRoundRect(ink, Offset(-10f, -2f), Size(7f, 13f + legSwing * 0.3f), CornerRadius(3f), style = Stroke(1.5f))
                                drawRoundRect(trim, Offset(3f, -2f), Size(7f, 13f - legSwing * 0.3f), CornerRadius(3f))
                                drawRoundRect(ink, Offset(3f, -2f), Size(7f, 13f - legSwing * 0.3f), CornerRadius(3f), style = Stroke(1.5f))
                                drawRoundRect(hat, Offset(-12f, 9f + legSwing * 0.3f), Size(11f, 5f), CornerRadius(2.5f))
                                drawRoundRect(ink, Offset(-12f, 9f + legSwing * 0.3f), Size(11f, 5f), CornerRadius(2.5f), style = Stroke(1.4f))
                                drawRoundRect(hat, Offset(2f, 9f - legSwing * 0.3f), Size(11f, 5f), CornerRadius(2.5f))
                                drawRoundRect(ink, Offset(2f, 9f - legSwing * 0.3f), Size(11f, 5f), CornerRadius(2.5f), style = Stroke(1.4f))

                                val tunic = Path().apply {
                                    moveTo(-13f, -18f)
                                    quadraticTo(0f, -22f, 13f, -18f)
                                    lineTo(15f, 0f)
                                    lineTo(-15f, 0f)
                                    close()
                                }
                                drawPath(tunic, color = coat)
                                drawPath(tunic, color = ink, style = Stroke(1.5f, join = StrokeJoin.Round))
                                drawRect(ink, Offset(-14f, -8f), Size(28f, 4.5f))
                                drawRect(gold, Offset(-3.5f, -9f), Size(7f, 6.5f))
                                drawRect(ink, Offset(-3.5f, -9f), Size(7f, 6.5f), style = Stroke(1.2f))

                                // Resting left arm
                                val leftArm = Path().apply {
                                    moveTo(-12f, -16f)
                                    quadraticTo(-18f, -11f, -14f, -3f)
                                }
                                drawPath(leftArm, color = coat, style = Stroke(6f, cap = StrokeCap.Round))
                                drawCircle(skin, 3.5f, Offset(-14f, -2f))
                                drawCircle(ink, 3.5f, Offset(-14f, -2f), style = Stroke(1.3f))

                                // Waving right arm
                                val waveDeg = if (isStill) 0f else sin((sec * 5.2f + elf.waveOffset).toDouble()).toFloat() * 20f
                                rotate(degrees = waveDeg, pivot = Offset(12f, -16f)) {
                                    val rightArm = Path().apply {
                                        moveTo(12f, -16f)
                                        quadraticTo(21f, -22f, 23f, -33f)
                                    }
                                    drawPath(rightArm, color = coat, style = Stroke(6f, cap = StrokeCap.Round))
                                    drawCircle(skin, 3.8f, Offset(23f, -34f))
                                    drawCircle(ink, 3.8f, Offset(23f, -34f), style = Stroke(1.3f))
                                }

                                drawElfHead(0f, -29f, surprised = false, palette = palette, hat = hat, trim = trim, skin = skin)
                            }
                            ElfState.WALK -> {
                                val stride = sin((sec * 11f + elf.waveOffset).toDouble()).toFloat()
                                scale(scaleX = elf.dir, scaleY = 1f, pivot = Offset.Zero) {
                                    drawLine(trim, Offset(-4f, -14f), Offset(-4f - stride * 8f, -2f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                    drawLine(trim, Offset(4f, -14f), Offset(4f + stride * 8f, -2f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                    drawOval(hat, Offset(-7.5f - stride * 8f, -5f), Size(11f, 6f))
                                    drawOval(ink, Offset(-7.5f - stride * 8f, -5f), Size(11f, 6f), style = Stroke(1.4f))
                                    drawOval(hat, Offset(0.5f + stride * 8f, -5f), Size(11f, 6f))
                                    drawOval(ink, Offset(0.5f + stride * 8f, -5f), Size(11f, 6f), style = Stroke(1.4f))

                                    val tunic = Path().apply {
                                        moveTo(-11f, -30f); lineTo(11f, -30f); lineTo(13f, -12f); lineTo(-13f, -12f); close()
                                    }
                                    drawPath(tunic, color = coat)
                                    drawPath(tunic, color = ink, style = Stroke(1.5f, join = StrokeJoin.Round))
                                    drawRect(ink, Offset(-12f, -20f), Size(24f, 4f))
                                    drawRect(gold, Offset(-3f, -21f), Size(6f, 6f))
                                    drawRect(ink, Offset(-3f, -21f), Size(6f, 6f), style = Stroke(1.2f))

                                    drawLine(coat, Offset(0f, -28f), Offset(stride * 11f, -17f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                    drawCircle(skin, 3.2f, Offset(stride * 11f, -16f))
                                    drawCircle(ink, 3.2f, Offset(stride * 11f, -16f), style = Stroke(1.2f))

                                    drawElfHead(0f, -41f, surprised = false, palette = palette, hat = hat, trim = trim, skin = skin)
                                }
                            }
                            ElfState.FALL -> {
                                drawLine(trim, Offset(-5f, -14f), Offset(-13f, -3f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                drawLine(trim, Offset(5f, -14f), Offset(13f, -3f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                drawCircle(hat, 4f, Offset(-14f, -2f))
                                drawCircle(ink, 4f, Offset(-14f, -2f), style = Stroke(1.4f))
                                drawCircle(hat, 4f, Offset(14f, -2f))
                                drawCircle(ink, 4f, Offset(14f, -2f), style = Stroke(1.4f))

                                val tunic = Path().apply {
                                    moveTo(-12f, -28f); lineTo(12f, -28f); lineTo(14f, -12f); lineTo(-14f, -12f); close()
                                }
                                drawPath(tunic, color = coat)
                                drawPath(tunic, color = ink, style = Stroke(1.5f, join = StrokeJoin.Round))
                                drawRect(ink, Offset(-13f, -20f), Size(26f, 4f))
                                drawRect(gold, Offset(-3f, -21f), Size(6f, 6f))
                                drawRect(ink, Offset(-3f, -21f), Size(6f, 6f), style = Stroke(1.2f))

                                drawLine(coat, Offset(-11f, -26f), Offset(-20f, -40f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                drawLine(coat, Offset(11f, -26f), Offset(20f, -40f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                                drawCircle(skin, 3.4f, Offset(-20f, -41f))
                                drawCircle(ink, 3.4f, Offset(-20f, -41f), style = Stroke(1.2f))
                                drawCircle(skin, 3.4f, Offset(20f, -41f))
                                drawCircle(ink, 3.4f, Offset(20f, -41f), style = Stroke(1.2f))

                                drawElfHead(0f, -39f, surprised = true, palette = palette, hat = hat, trim = trim, skin = skin)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawElfHead(
    cx: Float,
    cy: Float,
    surprised: Boolean,
    palette: HalftoneColors,
    hat: Color,
    trim: Color,
    skin: Color,
) {
    val ink = palette.ink
    val leftEar = Path().apply { moveTo(cx - 10f, cy - 1f); lineTo(cx - 18f, cy - 4f); lineTo(cx - 11f, cy + 4f); close() }
    val rightEar = Path().apply { moveTo(cx + 10f, cy - 1f); lineTo(cx + 18f, cy - 4f); lineTo(cx + 11f, cy + 4f); close() }
    drawPath(leftEar, skin); drawPath(leftEar, ink, style = Stroke(1.4f, join = StrokeJoin.Round))
    drawPath(rightEar, skin); drawPath(rightEar, ink, style = Stroke(1.4f, join = StrokeJoin.Round))

    drawCircle(skin, 11.5f, Offset(cx, cy))
    drawCircle(ink, 11.5f, Offset(cx, cy), style = Stroke(1.5f))
    drawCircle(palette.c1.copy(alpha = 0.35f), 2.2f, Offset(cx - 6f, cy + 3f))
    drawCircle(palette.c1.copy(alpha = 0.35f), 2.2f, Offset(cx + 6f, cy + 3f))
    drawCircle(ink, 1.7f, Offset(cx - 4f, cy - 1f))
    drawCircle(ink, 1.7f, Offset(cx + 4f, cy - 1f))
    if (surprised) {
        drawCircle(ink, 2.4f, Offset(cx, cy + 4.5f), style = Stroke(1.4f))
    } else {
        val smile = Path().apply {
            moveTo(cx - 3.5f, cy + 4f)
            quadraticTo(cx, cy + 7.2f, cx + 3.5f, cy + 4f)
        }
        drawPath(smile, ink, style = Stroke(1.4f, cap = StrokeCap.Round))
    }

    val hatPath = Path().apply {
        moveTo(cx - 12f, cy - 6f)
        quadraticTo(cx - 4f, cy - 23f, cx + 14f, cy - 21f)
        quadraticTo(cx + 10f, cy - 14f, cx + 12f, cy - 6f)
        close()
    }
    drawPath(hatPath, hat)
    drawPath(hatPath, ink, style = Stroke(1.5f, join = StrokeJoin.Round))
    drawRoundRect(trim, Offset(cx - 13f, cy - 9.5f), Size(26f, 5f), CornerRadius(2.5f))
    drawRoundRect(ink, Offset(cx - 13f, cy - 9.5f), Size(26f, 5f), CornerRadius(2.5f), style = Stroke(1.4f))
    drawCircle(trim, 3.6f, Offset(cx + 15f, cy - 20.5f))
    drawCircle(ink, 3.6f, Offset(cx + 15f, cy - 20.5f), style = Stroke(1.4f))
}

@Composable
internal fun HollyFlourishIcon(
    palette: HalftoneColors,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(width = 28.dp, height = 22.dp)) {
        val sx = size.width / 28f
        val sy = size.height / 22f
        scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
            val leftLeaf = Path().apply {
                moveTo(14f, 12f)
                cubicTo(9f, 6f, 3f, 7f, 2f, 12f)
                cubicTo(5f, 13f, 7f, 15f, 5f, 18f)
                cubicTo(9f, 18f, 12f, 15f, 14f, 12f)
                close()
            }
            val rightLeaf = Path().apply {
                moveTo(14f, 12f)
                cubicTo(19f, 6f, 25f, 7f, 26f, 12f)
                cubicTo(23f, 13f, 21f, 15f, 23f, 18f)
                cubicTo(19f, 18f, 16f, 15f, 14f, 12f)
                close()
            }
            drawPath(leftLeaf, palette.c2.copy(alpha = 0.88f))
            drawPath(rightLeaf, palette.c2.copy(alpha = 0.82f))
            drawCircle(palette.c1, 2.7f, Offset(14f, 11.5f))
            drawCircle(palette.c1, 2.2f, Offset(11.5f, 14f))
            drawCircle(palette.c1, 2.2f, Offset(16.5f, 14f))
        }
    }
}

@Composable
internal fun WeatherSnowdriftTrim(
    palette: HalftoneColors,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(width = 170.dp, height = 22.dp)) {
        val sx = size.width / 170f
        val sy = size.height / 22f
        scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
            val snow = Path().apply {
                moveTo(4f, 6f)
                cubicTo(26f, -2f, 54f, 10f, 84f, 4f)
                cubicTo(112f, -1f, 138f, 11f, 166f, 5f)
                cubicTo(154f, 14f, 132f, 16f, 114f, 11f)
                cubicTo(92f, 18f, 62f, 15f, 42f, 11f)
                cubicTo(24f, 16f, 10f, 12f, 4f, 6f)
                close()
            }
            drawPath(snow, Color.White.copy(alpha = 0.88f))
            drawPath(snow, palette.rule, style = Stroke(1f))
        }
    }
}
