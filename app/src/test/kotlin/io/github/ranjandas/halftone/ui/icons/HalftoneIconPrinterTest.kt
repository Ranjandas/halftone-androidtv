package io.github.ranjandas.halftone.ui.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HalftoneIconPrinterTest {

    @Test
    fun `prints drawable into fine 128px dot grid and caches by package and ink`() {
        val printer = HalftoneIconPrinter()
        val drawable = ShapeDrawable(OvalShape()).apply {
            paint.color = Color.BLACK
        }

        val printedA = printer.getPrintedIcon("com.example.app", drawable, Color.RED)
        val printedACached = printer.getPrintedIcon("com.example.app", drawable, Color.RED)
        val printedBlue = printer.getPrintedIcon("com.example.app", drawable, Color.BLUE)

        assertEquals(128, HalftoneIconPrinter.ICON_SIZE)
        assertEquals(4, HalftoneIconPrinter.CELL_SIZE)
        assertEquals(HalftoneIconPrinter.ICON_SIZE, printedA.width)
        assertEquals(HalftoneIconPrinter.ICON_SIZE, printedA.height)
        assertSame(printedA, printedACached)
        assertTrue(printedA !== printedBlue)

        val orig = printer.getOriginalIcon("com.example.app", drawable)
        val origCached = printer.getOriginalIcon("com.example.app", drawable)
        assertSame(orig, origCached)
    }

    @Test
    fun `extracts AdaptiveIconDrawable foreground cutout cleanly and leaves outer plate clear`() {
        val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        // Simulated YouTube / Disney+ adaptive icon: opaque solid blue plate + centered red oval logo
        val bg = ColorDrawable(Color.BLUE)
        val fgBmp = Bitmap.createBitmap(108, 108, Bitmap.Config.ARGB_8888)
        val fgCanvas = Canvas(fgBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED }
        fgCanvas.drawCircle(54f, 54f, 20f, paint)
        val fg = BitmapDrawable(res, fgBmp)
        val adaptive = AdaptiveIconDrawable(bg, fg)

        val out = HalftoneIconPrinter.printDrawableToHalftone(adaptive, Color.BLACK)
        assertEquals(128, out.width)
        assertEquals(128, out.height)

        // Center pixel has dark ink while corner edge pixels remain transparent (plate stripped)
        val centerAlpha = Color.alpha(out.getPixel(64, 64))
        val cornerAlpha = Color.alpha(out.getPixel(2, 2))
        assertTrue("Expected printed ink at icon center, got alpha=$centerAlpha", centerAlpha > 0)
        assertEquals("Expected adaptive background plate at corner to stay empty", 0, cornerAlpha)
    }

    @Test
    fun `rasterizeDrawable preserves aspect ratio of wide TV banners`() {
        val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        val wideBmp = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
        }
        val wide = BitmapDrawable(res, wideBmp)

        val out = HalftoneIconPrinter.rasterizeDrawable(wide, 128)
        // Wide 2:1 banner occupies y in [32, 96) with transparent letterbox bars top & bottom
        assertEquals(0, Color.alpha(out.getPixel(64, 10)))
        assertEquals(Color.GREEN, out.getPixel(64, 64))
        assertEquals(0, Color.alpha(out.getPixel(64, 118)))
    }
}
