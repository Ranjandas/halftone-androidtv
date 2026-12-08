package io.github.ranjandas.halftone.ui.wallpaper

import io.github.ranjandas.halftone.core.FallMotion
import io.github.ranjandas.halftone.core.MotionMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor

data class BlobPose(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
)

private data class BlobKeyframe(
    val fraction: Float,
    val tx: Float,
    val ty: Float,
    val scale: Float,
)

private data class BlobSpec(
    val durationSec: Float,
    val frames: List<BlobKeyframe>,
)

/**
 * Evaluates the 5 drifting ink blooms matching `app/css/launcher.css` keyframes (`f1..f5`).
 * Each CSS `.b` element is 1000x1000 centered at (500, 500) before `translate(tx, ty) scale(s)`.
 */
object BlobAnimator {
    private const val BASE_RADIUS = 500f

    private val SPECS = listOf(
        // f1: 34s
        BlobSpec(
            34f,
            listOf(
                BlobKeyframe(0.0f, -300f, -250f, 1.0f),
                BlobKeyframe(0.5f, 500f, 100f, 1.25f),
                BlobKeyframe(1.0f, 150f, 450f, 0.9f),
            ),
        ),
        // f2: 41s
        BlobSpec(
            41f,
            listOf(
                BlobKeyframe(0.0f, 1200f, -300f, 1.1f),
                BlobKeyframe(0.5f, 700f, 300f, 0.85f),
                BlobKeyframe(1.0f, 1300f, 500f, 1.2f),
            ),
        ),
        // f3: 47s
        BlobSpec(
            47f,
            listOf(
                BlobKeyframe(0.0f, 400f, 600f, 0.9f),
                BlobKeyframe(0.5f, -200f, 300f, 1.2f),
                BlobKeyframe(1.0f, 800f, -100f, 1.0f),
            ),
        ),
        // f4: 53s
        BlobSpec(
            53f,
            listOf(
                BlobKeyframe(0.0f, 1000f, 700f, 1.2f),
                BlobKeyframe(1.0f, 200f, -200f, 0.8f),
            ),
        ),
        // f5: 29s
        BlobSpec(
            29f,
            listOf(
                BlobKeyframe(0.0f, 600f, 100f, 0.6f),
                BlobKeyframe(1.0f, 1100f, 350f, 1.1f),
            ),
        ),
    )

    fun evaluateBlobs(elapsedSec: Float, motionMode: MotionMode): List<BlobPose> {
        val t = if (motionMode == MotionMode.STILL) 0f else elapsedSec.coerceAtLeast(0f)
        val speedFactor = if (motionMode == MotionMode.EINK) 0.7f else 1.0f

        return SPECS.map { spec ->
            val dur = spec.durationSec * speedFactor
            val rawCycle = (t / dur) % 2f
            val uLinear = if (rawCycle <= 1f) rawCycle else 2f - rawCycle
            val u = when (motionMode) {
                MotionMode.STILL -> 0f
                MotionMode.CALM -> easeInOut(uLinear)
                MotionMode.EINK -> {
                    // CSS steps(14, jump-none): 14 distinct frames across [0, 1]
                    val idx = floor(uLinear * 13.9999f).coerceIn(0f, 13f)
                    idx / 13f
                }
            }
            interpolateFrames(spec.frames, u)
        }
    }

    fun evaluateFallOffset(elapsedSec: Float, fall: FallMotion, motionMode: MotionMode): Float {
        if (motionMode == MotionMode.STILL || fall == FallMotion.NONE) return 0f
        val (durationSec, steps) = when (fall) {
            FallMotion.RAIN -> 1.6f to 4
            FallMotion.STORM -> 0.9f to 4
            FallMotion.SNOW -> 6.0f to 8
            FallMotion.NONE -> return 0f
        }
        val phase = (elapsedSec.coerceAtLeast(0f) / durationSec) % 1f
        val stepped = floor(phase * steps).coerceIn(0f, (steps - 1).toFloat()) / steps
        return stepped * 56f
    }

    private fun easeInOut(u: Float): Float = (0.5 * (1.0 - cos(PI * u.coerceIn(0f, 1f)))).toFloat()

    private fun interpolateFrames(frames: List<BlobKeyframe>, u: Float): BlobPose {
        val clamped = u.coerceIn(0f, 1f)
        for (i in 0 until frames.lastIndex) {
            val a = frames[i]
            val b = frames[i + 1]
            if (clamped <= b.fraction || i == frames.lastIndex - 1) {
                val span = (b.fraction - a.fraction).coerceAtLeast(1e-5f)
                val local = ((clamped - a.fraction) / span).coerceIn(0f, 1f)
                val tx = a.tx + (b.tx - a.tx) * local
                val ty = a.ty + (b.ty - a.ty) * local
                val scale = a.scale + (b.scale - a.scale) * local
                return BlobPose(
                    centerX = BASE_RADIUS + tx,
                    centerY = BASE_RADIUS + ty,
                    radius = BASE_RADIUS * scale,
                )
            }
        }
        val first = frames.first()
        return BlobPose(BASE_RADIUS + first.tx, BASE_RADIUS + first.ty, BASE_RADIUS * first.scale)
    }
}
