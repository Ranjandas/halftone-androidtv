package io.github.ranjandas.halftone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription as semanticsContentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

fun encodeQrMatrix(content: String, size: Int = 64): BitMatrix {
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
    )
    return QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
}

@Composable
fun QrCodeView(
    content: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 176.dp,
    contentDescription: String = "QR code",
) {
    val palette = LocalHalftonePalette.current
    val matrix = remember(content) { encodeQrMatrix(content) }

    Box(
        modifier = modifier
            .semantics { this.semanticsContentDescription = contentDescription }
            .clip(RoundedCornerShape(18.dp))
            .background(palette.paper)
            .border(2.dp, palette.rule, RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val cols = matrix.width
            val rows = matrix.height
            if (cols <= 0 || rows <= 0) return@Canvas
            val cellW = size.width / cols
            val cellH = size.height / rows
            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    if (matrix.get(x, y)) {
                        drawRect(
                            color = palette.ink,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f),
                        )
                    }
                }
            }
        }
    }
}
