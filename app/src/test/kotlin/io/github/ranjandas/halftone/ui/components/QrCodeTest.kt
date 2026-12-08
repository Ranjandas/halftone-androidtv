package io.github.ranjandas.halftone.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeTest {
    @Test
    fun `encodeQrMatrix produces square BitMatrix with dark and light modules`() {
        val matrix = encodeQrMatrix("https://ranjandas.github.io/halftone-androidtv/guide.html", 64)
        assertEquals(matrix.width, matrix.height)
        assertTrue(matrix.width >= 21)
        var darkCount = 0
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix.get(x, y)) darkCount++
            }
        }
        assertTrue(darkCount > 0)
        assertTrue(darkCount < matrix.width * matrix.height)
    }
}
