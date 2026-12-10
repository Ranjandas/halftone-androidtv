package io.github.ranjandas.halftone.ui.components

import android.view.ViewConfiguration
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.colorMix
import io.github.ranjandas.halftone.core.withAlpha
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalHalftoneFocused = compositionLocalOf { false }

/**
 * Computes the resting icon colour for a tile carrying `--hi = accentColor`:
 * `color-mix(in srgb, hi 80%, ink)` at rest, switching to `ink` on focus.
 */
@Composable
fun rememberTileIconColor(accentColor: Color, focused: Boolean = LocalHalftoneFocused.current): Color {
    val palette = LocalHalftonePalette.current
    if (focused) return palette.ink
    return Color(colorMix(accentColor.toArgb(), palette.ink.toArgb(), 0.80f))
}

internal const val FOCUSED_FILL_MIX = 0.08f
internal const val SELECTED_FILL_MIX = 0.28f
internal const val FOCUSED_DOT_STEP_DP = 9f
internal const val FOCUSED_DOT_RADIUS_DP = 0.9f
internal const val FOCUSED_DOT_ALPHA_LIGHT = 0.14f
internal const val FOCUSED_DOT_ALPHA_DARK = 0.24f

internal data class FocusableStyle(
    val baseFill: Color,
    val dotColor: Color,
    val contentColor: Color,
)

internal fun resolveFocusableStyle(
    palette: HalftoneColors,
    accentColor: Color,
    focused: Boolean,
    selected: Boolean,
    tinted: Boolean,
    fillOverride: Color?,
    contentColorOverride: Color?,
): FocusableStyle {
    val hiArgb = accentColor.toArgb()
    val paperArgb = palette.paper.toArgb()
    val inkArgb = palette.ink.toArgb()
    val cardArgb = palette.card.toArgb()

    // #60: Keep focused and selected clearly distinct — selected carries the accent fill;
    // focused uses a clean high-contrast paper surface (plus bold ink ring, halo & scale).
    val baseFill = when {
        focused && selected -> Color(colorMix(palette.accent.toArgb(), paperArgb, SELECTED_FILL_MIX))
        focused -> Color(colorMix(hiArgb, paperArgb, FOCUSED_FILL_MIX))
        fillOverride != null -> fillOverride
        selected -> Color(colorMix(palette.accent.toArgb(), paperArgb, SELECTED_FILL_MIX))
        tinted -> Color(colorMix(hiArgb, cardArgb, 0.13f))
        else -> palette.card
    }
    val dotBaseArgb = if (palette.isDark) {
        colorMix(hiArgb, paperArgb, 0.45f)
    } else {
        colorMix(hiArgb, inkArgb, 0.85f)
    }
    val dotAlpha = if (palette.isDark) FOCUSED_DOT_ALPHA_DARK else FOCUSED_DOT_ALPHA_LIGHT
    val dotColor = Color(withAlpha(dotBaseArgb, dotAlpha))
    val contentColor = when {
        focused -> palette.ink
        contentColorOverride != null -> contentColorOverride
        else -> palette.ink
    }
    return FocusableStyle(
        baseFill = baseFill,
        dotColor = dotColor,
        contentColor = contentColor,
    )
}

/**
 * Coloured e-ink TV focusable container:
 * - Resting: clean card (or faint 13% tint when [tinted]) + `2.dp` `rule` border.
 * - Selected (unfocused): soft accent fill (`28%` accent) + subtle accent border, no halo/scale.
 * - Focused: `1.06x` scale, crisp paper fill (or selected fill if also selected), `3.dp` `ink`
 *   border, `4.dp` `paper` halo + `4.dp` outer `ink` ring + `10.dp` drop lip.
 * - Supports D-pad OK tap, 550ms long-press OK, pointer clicks, and optional [onKeyEvent] interception.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HalftoneFocusable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalHalftonePalette.current.accent,
    cornerRadius: Dp = 22.dp,
    tinted: Boolean = true,
    selected: Boolean = false,
    isMoving: Boolean = false,
    fillOverride: Color? = null,
    contentColorOverride: Color? = null,
    motionMode: MotionMode = MotionMode.CALM,
    onLongClick: (() -> Unit)? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalHalftonePalette.current
    var focused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var longPressTriggered by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnKeyEvent by rememberUpdatedState(onKeyEvent)

    DisposableEffect(Unit) {
        onDispose {
            holdJob?.cancel()
            holdJob = null
        }
    }

    val targetScale = when {
        isMoving -> 1.07f
        focused -> 1.06f
        else -> 1f
    }
    val targetLiftDp = if (isMoving) -14f else 0f

    val animSpec = if (motionMode == MotionMode.STILL) SnapSpec<Float>() else tween(150)
    val scale by animateFloatAsState(targetScale, animSpec, label = "focusScale")
    val liftDp by animateFloatAsState(targetLiftDp, animSpec, label = "moveLift")

    val hiArgb = accentColor.toArgb()
    val inkArgb = palette.ink.toArgb()

    val style = resolveFocusableStyle(
        palette = palette,
        accentColor = accentColor,
        focused = focused,
        selected = selected,
        tinted = tinted,
        fillOverride = fillOverride,
        contentColorOverride = contentColorOverride,
    )
    val baseFill = style.baseFill
    val dotColor = style.dotColor
    val outerRingColor = palette.ink
    val dropLipColor = Color(withAlpha(inkArgb, if (palette.isDark) 0.45f else 0.28f))
    val restingBorderColor = if (selected) Color(colorMix(palette.accent.toArgb(), inkArgb, 0.55f)) else palette.rule
    val activeContentColor = style.contentColor

    val interactionSource = remember { MutableInteractionSource() }
    val dotPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
    val clipRoundRectPath = remember { Path() }

    Box(
        modifier = modifier
            .zIndex(if (isMoving || focused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftDp.dp.toPx()
            }
            .drawBehind {
                val rPx = cornerRadius.toPx()
                val baseRect = Rect(0f, 0f, size.width, size.height)
                val baseRoundRect = RoundRect(baseRect, CornerRadius(rPx, rPx))

                if (focused) {
                    // Drop lip shadow
                    val lipInset = 2.dp.toPx()
                    val lipDrop = 10.dp.toPx()
                    drawRoundRect(
                        color = dropLipColor,
                        topLeft = Offset(lipInset, lipDrop),
                        size = androidx.compose.ui.geometry.Size(
                            (size.width - lipInset * 2f).coerceAtLeast(0f),
                            size.height,
                        ),
                        cornerRadius = CornerRadius(rPx, rPx),
                    )
                    // Outer ink focus ring (8dp spread = 4dp ring outside 4dp paper halo)
                    val outerSpread = 8.dp.toPx()
                    drawRoundRect(
                        color = outerRingColor,
                        topLeft = Offset(-outerSpread, -outerSpread),
                        size = androidx.compose.ui.geometry.Size(
                            size.width + outerSpread * 2f,
                            size.height + outerSpread * 2f,
                        ),
                        cornerRadius = CornerRadius(rPx + outerSpread, rPx + outerSpread),
                    )
                    // Paper halo (4dp spread)
                    val paperSpread = 4.dp.toPx()
                    drawRoundRect(
                        color = palette.paper,
                        topLeft = Offset(-paperSpread, -paperSpread),
                        size = androidx.compose.ui.geometry.Size(
                            size.width + paperSpread * 2f,
                            size.height + paperSpread * 2f,
                        ),
                        cornerRadius = CornerRadius(rPx + paperSpread, rPx + paperSpread),
                    )
                }

                // Card background
                drawRoundRect(
                    color = baseFill,
                    cornerRadius = CornerRadius(rPx, rPx),
                )

                // Halftone dot matrix inside focused control (cached 1-cell repeating BitmapShader)
                if (focused) {
                    clipRoundRectPath.reset()
                    clipRoundRectPath.addRoundRect(baseRoundRect)
                    clipPath(clipRoundRectPath, ClipOp.Intersect) {
                        dotPaint.shader = HalftoneDotShaderCache.dotMatrixShader(
                            stepPx = FOCUSED_DOT_STEP_DP.dp.toPx(),
                            dotRadiusPx = FOCUSED_DOT_RADIUS_DP.dp.toPx(),
                            colorArgb = dotColor.toArgb(),
                        )
                        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, dotPaint)
                    }
                }

                // Moving outline (3dp dashed ink outline offset 6dp)
                if (isMoving) {
                    val moveSpread = 6.dp.toPx()
                    val dashLen = 10.dp.toPx()
                    drawRoundRect(
                        color = palette.ink,
                        topLeft = Offset(-moveSpread, -moveSpread),
                        size = androidx.compose.ui.geometry.Size(
                            size.width + moveSpread * 2f,
                            size.height + moveSpread * 2f,
                        ),
                        cornerRadius = CornerRadius(rPx + moveSpread, rPx + moveSpread),
                        style = Stroke(
                            width = 3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLen, dashLen * 0.7f)),
                        ),
                    )
                }
            }
            .drawWithContent {
                drawContent()
                val rPx = cornerRadius.toPx()
                val borderW = 2.dp.toPx()
                drawRoundRect(
                    color = if (focused) palette.ink else restingBorderColor,
                    cornerRadius = CornerRadius(rPx, rPx),
                    style = Stroke(width = borderW),
                )
            }
            .onPreviewKeyEvent { ev ->
                val isOk = ev.key == Key.DirectionCenter ||
                    ev.key == Key.Enter ||
                    ev.key == Key.NumPadEnter ||
                    ev.key == Key.Spacebar

                // #73: Once a long-press has triggered on OK, swallow any trailing repeat KeyDowns
                // and the releasing KeyUp before onKeyEvent (e.g. arrange mode) can see them.
                if (isOk && longPressTriggered) {
                    if (ev.type == KeyEventType.KeyUp) {
                        longPressTriggered = false
                        holdJob?.cancel()
                        holdJob = null
                    }
                    return@onPreviewKeyEvent true
                }

                if (currentOnKeyEvent?.invoke(ev) == true) return@onPreviewKeyEvent true
                if (!isOk) return@onPreviewKeyEvent false

                val nativeEv = ev.nativeKeyEvent
                val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong().coerceIn(350L, 550L)

                when (ev.type) {
                    KeyEventType.KeyDown -> {
                        if (nativeEv.repeatCount == 0) {
                            holdJob?.cancel()
                            longPressTriggered = false
                            if (currentOnLongClick != null) {
                                holdJob = scope.launch {
                                    delay(longPressTimeoutMs)
                                    if (!longPressTriggered) {
                                        longPressTriggered = true
                                        holdJob = null
                                        currentOnLongClick?.invoke()
                                    }
                                }
                            }
                        } else if (currentOnLongClick != null && !longPressTriggered) {
                            // Android TV sends repeatCount >= 1 (with FLAG_LONG_PRESS on the first repeat)
                            // for held remote buttons and `adb shell input keyevent --longpress`.
                            holdJob?.cancel()
                            holdJob = null
                            longPressTriggered = true
                            currentOnLongClick?.invoke()
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        holdJob?.cancel()
                        holdJob = null
                        val heldLongEnough = currentOnLongClick != null && (
                            (nativeEv.flags and android.view.KeyEvent.FLAG_CANCELED_LONG_PRESS) != 0 ||
                                (nativeEv.downTime > 0L && nativeEv.eventTime - nativeEv.downTime >= longPressTimeoutMs)
                            )
                        when {
                            longPressTriggered -> Unit
                            heldLongEnough -> currentOnLongClick?.invoke()
                            else -> currentOnClick()
                        }
                        longPressTriggered = false
                        true
                    }
                    else -> false
                }
            }
            .semantics {
                if (selected) {
                    semanticsSelected = true
                }
            }
            .onFocusChanged { state ->
                focused = state.isFocused
                if (!state.isFocused) {
                    holdJob?.cancel()
                    holdJob = null
                    longPressTriggered = false
                }
                onFocusChanged?.invoke(state.isFocused)
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = contentAlignment,
    ) {
        CompositionLocalProvider(
            LocalHalftoneFocused provides focused,
            LocalContentColor provides activeContentColor,
        ) {
            content()
        }
    }
}
