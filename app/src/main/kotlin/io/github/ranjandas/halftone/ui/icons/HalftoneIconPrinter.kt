package io.github.ranjandas.halftone.ui.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.ranjandas.halftone.core.IconHalftone
import kotlin.math.floor

/**
 * Renders Android TV app icons either as crisp original bitmaps or halftone-screened newsprint
 * dot grids in the active tile's ink color, cached in memory.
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
        const val ICON_SIZE = 88
        const val CELL_SIZE = 8

        fun printDrawableToHalftone(drawable: Drawable, inkArgb: Int): Bitmap {
            val source = rasterizeDrawable(drawable, ICON_SIZE)
            val pixels = IntArray(ICON_SIZE * ICON_SIZE)
            source.getPixels(pixels, 0, ICON_SIZE, 0, 0, ICON_SIZE, ICON_SIZE)
            val darkness = IconHalftone.iconDarknessFromArgb(pixels, ICON_SIZE, CELL_SIZE)
            source.recycle()

            return renderDotsBitmap(darkness, ICON_SIZE, CELL_SIZE, inkArgb)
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
                val r = darkness[i] * cell * 0.72f
                if (r < 1f) continue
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
            copy.setBounds(0, 0, size, size)
            copy.draw(canvas)
            return bmp
        }
    }
}
