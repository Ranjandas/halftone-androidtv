package io.github.ranjandas.halftone.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.min

const val STAGE_WIDTH = 1920f
const val STAGE_HEIGHT = 1080f
internal const val PALETTE_CROSSFADE_MS = 600

/**
 * Scales Halftone's 1920x1080 logical stage to fit any TV resolution (720p, 1080p, 4K)
 * with letterbox/pillarbox in black and a clean virtual density (`1.dp == scale px`).
 *
 * When [animatePaletteTransition] is true, theme switches capture the previous frame in a GPU
 * [androidx.compose.ui.graphics.layer.GraphicsLayer] and crossfade it out over [PALETTE_CROSSFADE_MS]
 * strictly in the draw phase — giving a 60 fps fade with a single recomposition (#120).
 */
@Composable
fun TvStageLayout(
    palette: HalftoneColors,
    modifier: Modifier = Modifier,
    animatePaletteTransition: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val themeKey = "${palette.themeId}:${palette.isDark}"
    val snapshotLayer = rememberGraphicsLayer()
    val fadeAlpha = remember { Animatable(0f) }
    var lastThemeKey by remember { mutableStateOf(themeKey) }
    val hasSnapshotRef = remember { BooleanArray(1) }
    var isCrossfading by remember { mutableStateOf(false) }

    LaunchedEffect(themeKey, animatePaletteTransition) {
        if (themeKey == lastThemeKey) return@LaunchedEffect
        if (!animatePaletteTransition || !hasSnapshotRef[0]) {
            lastThemeKey = themeKey
            isCrossfading = false
            fadeAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        isCrossfading = true
        lastThemeKey = themeKey
        try {
            fadeAlpha.snapTo(1f)
            fadeAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = PALETTE_CROSSFADE_MS, easing = FastOutSlowInEasing),
            )
        } finally {
            isCrossfading = false
            fadeAlpha.snapTo(0f)
        }
    }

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
            ),
        ) {
            Box(
                modifier = Modifier
                    .requiredSize(STAGE_WIDTH.dp, STAGE_HEIGHT.dp)
                    .background(palette.paper)
                    .clipToBounds()
                    .drawWithContent {
                        if (!animatePaletteTransition) {
                            drawContent()
                            return@drawWithContent
                        }
                        val themePending = themeKey != lastThemeKey
                        if (!isCrossfading && !themePending) {
                            if (size.width > 0f && size.height > 0f) {
                                snapshotLayer.alpha = 1f
                                snapshotLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                hasSnapshotRef[0] = true
                                drawLayer(snapshotLayer)
                            } else {
                                drawContent()
                            }
                        } else {
                            drawContent()
                            val overlayAlpha = if (themePending) 1f else fadeAlpha.value
                            if (hasSnapshotRef[0] && overlayAlpha > 0.001f) {
                                snapshotLayer.alpha = overlayAlpha
                                drawLayer(snapshotLayer)
                            }
                        }
                    },
                content = content,
            )
        }
    }
}
