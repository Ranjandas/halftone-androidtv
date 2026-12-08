package io.github.ranjandas.halftone.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import io.github.ranjandas.halftone.core.WallpaperPattern
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Thread-safe cache of 1-cell repeating [BitmapShader] tiles so focused cards, poster artworks,
 * and Settings mini previews paint halftone screens in a single GPU rect draw instead of
 * thousands of individual drawCircle calls.
 */
object HalftoneDotShaderCache {
    private val cache = object : LruCache<String, BitmapShader>(96) {}

    fun dotMatrixShader(
        stepPx: Float,
        dotRadiusPx: Float,
        colorArgb: Int,
    ): BitmapShader {
        val tile = stepPx.roundToInt().coerceAtLeast(2)
        val radiusKey = (dotRadiusPx * 10f).roundToInt().coerceAtLeast(1)
        val key = "dot|$tile|$radiusKey|$colorArgb"
        synchronized(cache) {
            cache.get(key)?.let { return it }
        }

        val bmp = Bitmap.createBitmap(tile, tile, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            style = Paint.Style.FILL
        }
        canvas.drawCircle(tile * 0.5f, tile * 0.5f, radiusKey / 10f, paint)

        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        synchronized(cache) {
            cache.put(key, shader)
        }
        return shader
    }

    fun miniPatternShader(
        pattern: WallpaperPattern,
        stepPx: Float,
        paperArgb: Int,
    ): BitmapShader? {
        if (pattern == WallpaperPattern.NONE || pattern == WallpaperPattern.WEATHER || pattern == WallpaperPattern.RIPPLE) {
            return null
        }
        val stepInt = stepPx.roundToInt().coerceAtLeast(2)
        val key = "mini|${pattern.id}|$stepInt|$paperArgb"
        synchronized(cache) {
            cache.get(key)?.let { return it }
        }

        val tile = when (pattern) {
            WallpaperPattern.DITHER -> stepInt
            else -> stepInt
        }
        val bmp = Bitmap.createBitmap(tile, tile, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paperArgb
            style = Paint.Style.FILL
        }

        when (pattern) {
            WallpaperPattern.DOTS, WallpaperPattern.STIPPLE -> {
                val r = if (pattern == WallpaperPattern.DOTS) tile * 0.28f else tile * 0.18f
                canvas.drawCircle(tile * 0.5f, tile * 0.5f, r, paint)
            }
            WallpaperPattern.LINES -> {
                canvas.drawRect(0f, 0f, tile.toFloat(), tile * 0.55f, paint)
            }
            WallpaperPattern.HATCH -> {
                val w = tile * 0.25f
                canvas.drawRect(0f, 0f, tile.toFloat(), w, paint)
                canvas.drawRect(0f, 0f, w, tile.toFloat(), paint)
            }
            WallpaperPattern.DITHER -> {
                val half = ceil(tile * 0.5f)
                canvas.drawRect(0f, 0f, half, half, paint)
                canvas.drawRect(half, half, tile.toFloat(), tile.toFloat(), paint)
            }
            else -> Unit
        }

        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        synchronized(cache) {
            cache.put(key, shader)
        }
        return shader
    }
}
