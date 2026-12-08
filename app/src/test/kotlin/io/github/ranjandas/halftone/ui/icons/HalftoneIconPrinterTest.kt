package io.github.ranjandas.halftone.ui.icons

import android.graphics.Color
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HalftoneIconPrinterTest {

    @Test
    fun `prints drawable into dot-screened ImageBitmap and caches by package and ink`() {
        val printer = HalftoneIconPrinter()
        val drawable = ShapeDrawable(OvalShape()).apply {
            paint.color = Color.BLACK
        }

        val printedA = printer.getPrintedIcon("com.example.app", drawable, Color.RED)
        val printedACached = printer.getPrintedIcon("com.example.app", drawable, Color.RED)
        val printedBlue = printer.getPrintedIcon("com.example.app", drawable, Color.BLUE)

        assertEquals(HalftoneIconPrinter.ICON_SIZE, printedA.width)
        assertEquals(HalftoneIconPrinter.ICON_SIZE, printedA.height)
        assertSame(printedA, printedACached)
        assertTrue(printedA !== printedBlue)

        val orig = printer.getOriginalIcon("com.example.app", drawable)
        val origCached = printer.getOriginalIcon("com.example.app", drawable)
        assertSame(orig, origCached)
    }
}
