package io.github.ranjandas.halftone.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.core.withAlpha
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.STAGE_HEIGHT
import io.github.ranjandas.halftone.ui.theme.STAGE_WIDTH
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Hardware-accelerated GPU Canvas wallpaper path for API 26–32 TVs/boxes (e.g. Shield TV,
 * Chromecast with Google TV). Pre-bakes inverse paper-screen tiles and paper fibre grain into
 * cached BitmapShaders so per-frame drawing requires zero offscreen layer allocations.
 */
@Composable
fun CanvasWallpaperFallbackLayer(
    state: WallpaperState,
    palette: HalftoneColors,
    elapsedSecProvider: () -> Float,
    inkAlphaProvider: () -> Float = { 1f },
    modifier: Modifier = Modifier,
) {
    val paperArgb = palette.paper.toArgb()
    val blobColors = remember(palette.c1, palette.c2, palette.c3, palette.c4, palette.c5) {
        intArrayOf(
            palette.c1.toArgb(),
            palette.c2.toArgb(),
            palette.c3.toArgb(),
            palette.c4.toArgb(),
            palette.c5.toArgb(),
        )
    }

    val inverseMaskBitmap = remember(state.pattern, state.stepPx, paperArgb) {
        buildInverseScreenBitmap(state.pattern, state.stepPx, paperArgb)
    }
    val inverseMaskShader = remember(inverseMaskBitmap) {
        inverseMaskBitmap?.let {
            BitmapShader(it, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }
    val fibreBitmap = remember { buildFibreNoiseBitmap() }
    val fibreShader = remember(fibreBitmap) {
        BitmapShader(fibreBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    val blobPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val maskPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val washPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val fibrePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val warmPaint = remember {
        Paint().apply {
            val matrix = ColorMatrix().apply {
                set(
                    floatArrayOf(
                        0.72f + 0.28f * 0.393f, 0.28f * 0.769f, 0.28f * 0.189f, 0f, 0f,
                        0.28f * 0.349f, 0.72f + 0.28f * 0.686f, 0.28f * 0.168f, 0f, 0f,
                        0.28f * 0.272f, 0.28f * 0.534f, 0.72f + 0.28f * 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                postConcat(ColorMatrix().apply { setScale(0.90f, 0.90f, 0.90f, 1f) })
            }
            colorFilter = ColorMatrixColorFilter(matrix)
        }
    }
    val shaderMatrix = remember { Matrix() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = elapsedSecProvider()
        val blobs = BlobAnimator.evaluateBlobs(t, state.motionMode)
        val fallOffset = BlobAnimator.evaluateFallOffset(t, state.fallMotion, state.motionMode)
        val inkAlpha = inkAlphaProvider().coerceIn(0f, 1f)

        val sx = size.width / STAGE_WIDTH
        val sy = size.height / STAGE_HEIGHT
        val nc = drawContext.canvas.nativeCanvas
        val outerSave = if (state.warmNightTint) {
            nc.saveLayer(0f, 0f, size.width, size.height, warmPaint)
        } else {
            nc.save()
        }

        nc.scale(sx, sy)

        // 1. Paper stock base
        nc.drawColor(paperArgb)

        // 2. Five soft ink blooms
        val effectiveBlobOpacity = palette.blobOpacity * inkAlpha
        for (i in blobs.indices) {
            val b = blobs[i]
            val c = blobColors[i]
            val reach = b.radius * 0.65f + 70f
            val cFull = withAlpha(c, effectiveBlobOpacity)
            val cMid = withAlpha(c, effectiveBlobOpacity * 0.45f)
            val cZero = withAlpha(c, 0f)
            blobPaint.shader = RadialGradient(
                b.centerX,
                b.centerY,
                reach,
                intArrayOf(cFull, cMid, cZero),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            nc.drawCircle(b.centerX, b.centerY, reach, blobPaint)
        }

        // 3. Inverse paper screen mask (paper-colored sheet with holes where ink dots show)
        if (state.pattern == WallpaperPattern.RIPPLE) {
            drawInverseRippleScreen(nc, state.stepPx, fallOffset, paperArgb, maskPaint)
        } else if (inverseMaskShader != null) {
            shaderMatrix.reset()
            shaderMatrix.postTranslate(0f, fallOffset)
            shaderMatrix.postRotate(state.rotationDeg, STAGE_WIDTH / 2f, STAGE_HEIGHT / 2f)
            inverseMaskShader.setLocalMatrix(shaderMatrix)
            maskPaint.shader = inverseMaskShader
            nc.drawRect(0f, 0f, STAGE_WIDTH, STAGE_HEIGHT, maskPaint)
        }

        // 4. Radial + bottom paper wash
        val washOuter = withAlpha(paperArgb, 0f)
        val washInner = withAlpha(paperArgb, 0.80f)
        washPaint.shader = RadialGradient(
            STAGE_WIDTH * 0.18f,
            STAGE_HEIGHT * 0.26f,
            780f,
            intArrayOf(washInner, washOuter),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        nc.drawRect(0f, 0f, STAGE_WIDTH, STAGE_HEIGHT, washPaint)

        washPaint.shader = android.graphics.LinearGradient(
            0f,
            STAGE_HEIGHT,
            0f,
            STAGE_HEIGHT * 0.70f,
            washInner,
            washOuter,
            Shader.TileMode.CLAMP,
        )
        nc.drawRect(0f, STAGE_HEIGHT * 0.70f, STAGE_WIDTH, STAGE_HEIGHT, washPaint)

        // 5. Delicate paper tooth on patterned screens only; Smooth mode is grain-free
        if (state.pattern != WallpaperPattern.NONE && state.pattern != WallpaperPattern.WEATHER) {
            fibrePaint.shader = fibreShader
            fibrePaint.alpha = (palette.fibreOpacity * 0.5f * 255f).roundToInt().coerceIn(0, 255)
            nc.drawRect(0f, 0f, STAGE_WIDTH, STAGE_HEIGHT, fibrePaint)
        }

        nc.restoreToCount(outerSave)
    }
}

private fun drawInverseRippleScreen(
    nc: AndroidCanvas,
    stepPx: Float,
    fallOffset: Float,
    paperArgb: Int,
    paint: Paint,
) {
    paint.shader = null
    paint.color = paperArgb
    paint.style = Paint.Style.STROKE
    val bandGap = stepPx * 0.60f
    paint.strokeWidth = bandGap
    val cx = STAGE_WIDTH * 0.42f
    val cy = STAGE_HEIGHT * 0.46f
    val maxR = hypot(STAGE_WIDTH, STAGE_HEIGHT)
    var r = (stepPx * 0.40f + bandGap * 0.5f) + (fallOffset % stepPx)
    while (r < maxR) {
        nc.drawCircle(cx, cy, r, paint)
        r += stepPx
    }
    paint.style = Paint.Style.FILL
}

internal fun buildInverseScreenBitmap(
    pattern: WallpaperPattern,
    stepPx: Float,
    paperArgb: Int,
): Bitmap? {
    if (pattern == WallpaperPattern.NONE || pattern == WallpaperPattern.WEATHER || pattern == WallpaperPattern.RIPPLE) {
        return null
    }
    if (pattern == WallpaperPattern.STIPPLE) {
        val size = (stepPx * 12f).roundToInt().coerceIn(64, 192)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = tileNoise(x, y, size)
                val inkAlpha = ((n - 0.45f) / 0.13f).coerceIn(0f, 1f)
                pixels[y * size + x] = withAlpha(paperArgb, 1f - inkAlpha)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return bmp
    }

    val tileSize = when (pattern) {
        WallpaperPattern.DITHER -> (stepPx.roundToInt().coerceAtLeast(4)) * 2
        else -> (stepPx * 4f).roundToInt().coerceAtLeast(16)
    }
    val bmp = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
    }
    c.drawColor(paperArgb)

    when (pattern) {
        WallpaperPattern.DOTS -> {
            val r = stepPx * 0.36f
            var y = stepPx * 0.5f
            while (y < tileSize) {
                var x = stepPx * 0.5f
                while (x < tileSize) {
                    c.drawCircle(x, y, r, clearPaint)
                    x += stepPx
                }
                y += stepPx
            }
        }
        WallpaperPattern.LINES -> {
            val h = stepPx * 0.38f
            var y = 0f
            while (y < tileSize) {
                c.drawRect(0f, y, tileSize.toFloat(), y + h, clearPaint)
                y += stepPx
            }
        }
        WallpaperPattern.HATCH -> {
            val w = stepPx * 0.22f
            var pos = 0f
            while (pos < tileSize) {
                c.drawRect(0f, pos, tileSize.toFloat(), pos + w, clearPaint)
                c.drawRect(pos, 0f, pos + w, tileSize.toFloat(), clearPaint)
                pos += stepPx
            }
        }
        WallpaperPattern.DITHER -> {
            val half = ceil(stepPx * 0.5f)
            var row = 0
            var y = 0f
            while (y < tileSize) {
                var col = 0
                var x = 0f
                while (x < tileSize) {
                    if ((row + col) % 2 == 0) {
                        c.drawRect(x, y, x + half, y + half, clearPaint)
                    }
                    col++
                    x += half
                }
                row++
                y += half
            }
        }
        else -> Unit
    }
    return bmp
}

private fun buildFibreNoiseBitmap(size: Int = 256): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            val n = tileNoise(x, y, size)
            val shade = (n * 0.07f)
            val alpha = (shade * 255f).roundToInt().coerceIn(0, 18)
            pixels[y * size + x] = (alpha shl 24) or 0x7A6E5C
        }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
}

private fun tileNoise(x: Int, y: Int, period: Int): Float {
    fun hash(ix: Int, iy: Int): Float {
        val wx = ((ix % period) + period) % period
        val wy = ((iy % period) + period) % period
        var h = wx * 374761393 + wy * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65535f
    }

    fun smooth(fx: Float, fy: Float, scale: Int): Float {
        val px = fx / scale
        val py = fy / scale
        val x0 = floor(px).toInt()
        val y0 = floor(py).toInt()
        val tx = px - x0
        val ty = py - y0
        val u = tx * tx * (3f - 2f * tx)
        val v = ty * ty * (3f - 2f * ty)
        val a = hash(x0, y0)
        val b = hash(x0 + 1, y0)
        val c = hash(x0, y0 + 1)
        val d = hash(x0 + 1, y0 + 1)
        return (a + (b - a) * u) + ((c + (d - c) * u) - (a + (b - a) * u)) * v
    }

    return 0.60f * smooth(x.toFloat(), y.toFloat(), 2) +
        0.40f * hash(x, y)
}
