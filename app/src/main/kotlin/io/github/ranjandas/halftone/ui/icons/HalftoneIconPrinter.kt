package io.github.ranjandas.halftone.ui.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.ranjandas.halftone.core.IconHalftone
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Renders Android TV app icons either as crisp aspect-preserving original bitmaps or fine
 * 32×32 halftone-screened newsprint dot grids in the active tile's ink color, cached in memory.
 */
class HalftoneIconPrinter(
    maxEntries: Int = 128,
) {
    private val cache = LruCache<String, ImageBitmap>(maxEntries)

    fun getPrintedIcon(
        packageName: String,
        drawable: Drawable,
        inkArgb: Int,
    ): ImageBitmap {
        val key = "printed|$packageName|$inkArgb"
        cache.get(key)?.let { return it }

        val rendered = printDrawableToHalftone(drawable, inkArgb).asImageBitmap()
        cache.put(key, rendered)
        return rendered
    }

    fun getOriginalIcon(
        packageName: String,
        drawable: Drawable,
    ): ImageBitmap {
        val key = "orig|$packageName"
        cache.get(key)?.let { return it }

        val rendered = rasterizeDrawable(drawable, ICON_SIZE).asImageBitmap()
        cache.put(key, rendered)
        return rendered
    }

    fun clear() {
        cache.evictAll()
    }

    companion object {
        const val ICON_SIZE = 128
        const val CELL_SIZE = 4

        fun printDrawableToHalftone(drawable: Drawable, inkArgb: Int): Bitmap {
            val adaptiveDarkness = if (drawable is AdaptiveIconDrawable) {
                tryExtractAdaptiveForegroundDarkness(drawable, ICON_SIZE, CELL_SIZE)
            } else {
                null
            }

            val darkness = adaptiveDarkness ?: run {
                val source = rasterizeDrawable(drawable, ICON_SIZE)
                val pixels = IntArray(ICON_SIZE * ICON_SIZE)
                source.getPixels(pixels, 0, ICON_SIZE, 0, 0, ICON_SIZE, ICON_SIZE)
                source.recycle()
                IconHalftone.iconDarknessFromArgb(pixels, ICON_SIZE, CELL_SIZE)
            }

            return renderDotsBitmap(darkness, ICON_SIZE, CELL_SIZE, inkArgb)
        }

        internal fun tryExtractAdaptiveForegroundDarkness(
            drawable: AdaptiveIconDrawable,
            size: Int,
            cell: Int,
        ): FloatArray? {
            val fg = drawable.foreground ?: return null
            val bleed = (size * 0.25f).roundToInt()

            val fgBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val fgCanvas = Canvas(fgBmp)
            val fgCopy = fg.constantState?.newDrawable()?.mutate() ?: fg
            fgCopy.setBounds(-bleed, -bleed, size + bleed, size + bleed)
            fgCopy.draw(fgCanvas)

            val fgPixels = IntArray(size * size)
            fgBmp.getPixels(fgPixels, 0, size, 0, 0, size, size)
            fgBmp.recycle()

            var opaqueCount = 0
            for (px in fgPixels) {
                if (((px ushr 24) and 0xFF) > 20) opaqueCount++
            }
            val coverage = opaqueCount.toFloat() / (size * size).toFloat()
            if (coverage !in 0.02f..0.88f) return null

            val bgPixels = drawable.background?.let { bg ->
                val bgBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val bgCanvas = Canvas(bgBmp)
                val bgCopy = bg.constantState?.newDrawable()?.mutate() ?: bg
                bgCopy.setBounds(-bleed, -bleed, size + bleed, size + bleed)
                bgCopy.draw(bgCanvas)
                IntArray(size * size).also { arr ->
                    bgBmp.getPixels(arr, 0, size, 0, 0, size, size)
                    bgBmp.recycle()
                }
            }

            val inkMask = FloatArray(size * size)
            val rawAlpha = FloatArray(size * size)
            var maxInk = 0f
            for (i in fgPixels.indices) {
                val fp = fgPixels[i]
                val fgA = ((fp ushr 24) and 0xFF) / 255f
                rawAlpha[i] = fgA
                if (fgA <= 0.02f) continue

                val ink = if (bgPixels != null) {
                    val bp = bgPixels[i]
                    val bgA = ((bp ushr 24) and 0xFF) / 255f
                    if (bgA <= 0.1f) {
                        fgA
                    } else {
                        val dr = ((fp ushr 16) and 0xFF) - ((bp ushr 16) and 0xFF)
                        val dg = ((fp ushr 8) and 0xFF) - ((bp ushr 8) and 0xFF)
                        val db = (fp and 0xFF) - (bp and 0xFF)
                        val dist = hypot(hypot(dr.toDouble(), dg.toDouble()), db.toDouble()).toFloat() / 255f
                        fgA * min(1f, dist * 2.0f)
                    }
                } else {
                    fgA
                }
                inkMask[i] = ink
                if (ink > maxInk) maxInk = ink
            }

            val activeMask = if (maxInk >= 0.05f) inkMask else rawAlpha

            // Auto-crop active ink region so logos fill the halftone grid without excess padding
            var minX = size
            var minY = size
            var maxX = -1
            var maxY = -1
            for (y in 0 until size) {
                val rowOff = y * size
                for (x in 0 until size) {
                    if (activeMask[rowOff + x] > 0.12f) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (maxX < minX || maxY < minY) return null

            val boxW = maxX - minX + 1
            val boxH = maxY - minY + 1
            val pad = max(4, (max(boxW, boxH) * 0.08f).roundToInt())
            val cropL = max(0, minX - pad)
            val cropT = max(0, minY - pad)
            val cropR = min(size - 1, maxX + pad)
            val cropB = min(size - 1, maxY + pad)
            val cropW = (cropR - cropL + 1).coerceAtLeast(1)
            val cropH = (cropB - cropT + 1).coerceAtLeast(1)

            val normMask = FloatArray(size * size)
            val fitScale = min(size.toFloat() / cropW.toFloat(), size.toFloat() / cropH.toFloat())
            val targetW = cropW * fitScale
            val targetH = cropH * fitScale
            val offX = (size - targetW) * 0.5f
            val offY = (size - targetH) * 0.5f

            for (y in 0 until size) {
                val srcY = (y + 0.5f - offY) / fitScale + cropT - 0.5f
                if (srcY < 0f || srcY >= size - 1f) continue
                val y0 = srcY.toInt().coerceIn(0, size - 2)
                val ty = srcY - y0
                for (x in 0 until size) {
                    val srcX = (x + 0.5f - offX) / fitScale + cropL - 0.5f
                    if (srcX < 0f || srcX >= size - 1f) continue
                    val x0 = srcX.toInt().coerceIn(0, size - 2)
                    val tx = srcX - x0
                    val a = activeMask[y0 * size + x0]
                    val b = activeMask[y0 * size + x0 + 1]
                    val c = activeMask[(y0 + 1) * size + x0]
                    val d = activeMask[(y0 + 1) * size + x0 + 1]
                    val top = a + (b - a) * tx
                    val bot = c + (d - c) * tx
                    normMask[y * size + x] = (top + (bot - top) * ty).coerceIn(0f, 1f)
                }
            }

            val n = floor(size.toDouble() / cell).toInt().coerceAtLeast(1)
            val out = FloatArray(n * n)
            var peak = 0f
            for (cy in 0 until n) {
                for (cx in 0 until n) {
                    var sum = 0.0
                    for (dy in 0 until cell) {
                        val row = (cy * cell + dy) * size + cx * cell
                        for (dx in 0 until cell) {
                            sum += normMask[row + dx]
                        }
                    }
                    val avg = (sum / (cell * cell)).toFloat().coerceIn(0f, 1f)
                    out[cy * n + cx] = avg
                    if (avg > peak) peak = avg
                }
            }
            if (peak > 0f) {
                for (i in out.indices) {
                    out[i] = (out[i] / peak).toDouble().pow(0.6).toFloat()
                }
            }
            return out
        }

        fun renderDotsBitmap(
            darkness: FloatArray,
            size: Int,
            cell: Int,
            inkArgb: Int,
        ): Bitmap {
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkArgb
                style = Paint.Style.FILL
            }
            val cols = floor(size.toDouble() / cell).toInt().coerceAtLeast(1)
            for (i in darkness.indices) {
                val r = darkness[i] * cell * 0.68f
                if (r < 0.45f) continue
                val cx = (i % cols) * cell + cell * 0.5f
                val cy = (i / cols) * cell + cell * 0.5f
                canvas.drawCircle(cx, cy, r, paint)
            }
            return out
        }

        fun rasterizeDrawable(drawable: Drawable, size: Int): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable
            if (copy is AdaptiveIconDrawable) {
                val bleed = (size * 0.25f).roundToInt()
                copy.setBounds(-bleed, -bleed, size + bleed, size + bleed)
                copy.draw(canvas)
                return bmp
            }
            val w = copy.intrinsicWidth
            val h = copy.intrinsicHeight
            if (w > 0 && h > 0) {
                val scale = min(size.toFloat() / w.toFloat(), size.toFloat() / h.toFloat())
                val drawW = (w * scale).roundToInt().coerceAtLeast(1)
                val drawH = (h * scale).roundToInt().coerceAtLeast(1)
                val left = (size - drawW) / 2
                val top = (size - drawH) / 2
                copy.setBounds(left, top, left + drawW, top + drawH)
            } else {
                copy.setBounds(0, 0, size, size)
            }
            copy.draw(canvas)
            return bmp
        }
    }
}
