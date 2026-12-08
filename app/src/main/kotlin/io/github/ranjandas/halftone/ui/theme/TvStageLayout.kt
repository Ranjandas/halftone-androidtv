package io.github.ranjandas.halftone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.min

const val STAGE_WIDTH = 1920f
const val STAGE_HEIGHT = 1080f

/**
 * Scales Halftone's 1920x1080 logical stage to fit any TV resolution (720p, 1080p, 4K)
 * with letterbox/pillarbox in black and a clean virtual density (`1.dp == scale px`).
 */
@Composable
fun TvStageLayout(
    palette: HalftoneColors,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val pxW = constraints.maxWidth.toFloat()
        val pxH = constraints.maxHeight.toFloat()
        val scale = min(pxW / STAGE_WIDTH, pxH / STAGE_HEIGHT).coerceAtLeast(0.01f)

        CompositionLocalProvider(
            LocalDensity provides Density(density = scale, fontScale = 1f),
            LocalHalftonePalette provides palette,
            LocalContentColor provides palette.ink,
            LocalTextStyle provides TextStyle(
                fontFamily = HalftoneTypography.Figtree,
                color = palette.ink,
            ),
        ) {
            Box(
                modifier = Modifier
                    .requiredSize(STAGE_WIDTH.dp, STAGE_HEIGHT.dp)
                    .background(palette.paper)
                    .clipToBounds(),
                content = content,
            )
        }
    }
}
