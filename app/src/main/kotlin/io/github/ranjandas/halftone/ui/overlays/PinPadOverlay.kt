package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

@Composable
fun PinPadOverlay(
    sessionKey: Any,
    title: String,
    expectedPin: String?,
    motionMode: MotionMode,
    wrongMessage: String = "Wrong PIN. Try again.",
    onAccepted: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    var digits by remember(sessionKey) { mutableStateOf("") }
    var errorMsg by remember(sessionKey) { mutableStateOf("") }
    val firstDigitRequester = remember(sessionKey) { FocusRequester() }

    LaunchedEffect(sessionKey) {
        runCatching { firstDigitRequester.requestFocus() }
    }

    fun pushDigit(d: Char) {
        if (digits.length >= 4) return
        val next = digits + d
        digits = next
        if (errorMsg.isNotEmpty()) errorMsg = ""
        if (next.length == 4) {
            if (expectedPin == null || next == expectedPin) {
                onAccepted(next)
            } else {
                digits = ""
                errorMsg = wrongMessage
            }
        }
    }

    fun backspace() {
        if (digits.isNotEmpty()) {
            digits = digits.dropLast(1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.paper.copy(alpha = 0.94f))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || ev.nativeKeyEvent.repeatCount != 0) {
                    return@onPreviewKeyEvent false
                }
                when (ev.key) {
                    Key.Zero, Key.NumPad0 -> { pushDigit('0'); true }
                    Key.One, Key.NumPad1 -> { pushDigit('1'); true }
                    Key.Two, Key.NumPad2 -> { pushDigit('2'); true }
                    Key.Three, Key.NumPad3 -> { pushDigit('3'); true }
                    Key.Four, Key.NumPad4 -> { pushDigit('4'); true }
                    Key.Five, Key.NumPad5 -> { pushDigit('5'); true }
                    Key.Six, Key.NumPad6 -> { pushDigit('6'); true }
                    Key.Seven, Key.NumPad7 -> { pushDigit('7'); true }
                    Key.Eight, Key.NumPad8 -> { pushDigit('8'); true }
                    Key.Nine, Key.NumPad9 -> { pushDigit('9'); true }
                    Key.Backspace -> { backspace(); true }
                    Key.Back, Key.Escape -> { onCancel(); true }
                    else -> false
                }
            }
            .testTag("pin_pad_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            Text(
                text = title,
                fontFamily = HalftoneTypography.Literata,
                fontSize = 60.sp,
                color = palette.ink,
                modifier = Modifier.testTag("pin_title"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                for (i in 0 until 4) {
                    val filled = i < digits.length
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .then(
                                if (filled) Modifier.background(palette.ink) else Modifier,
                            )
                            .border(3.dp, palette.ink, CircleShape)
                            .testTag("pin_dot_$i"),
                    )
                }
            }

            Text(
                text = errorMsg,
                fontSize = 26.sp,
                color = palette.soft,
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .testTag("pin_error"),
            )

            val keypadRows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Cancel", "0", "Delete"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                keypadRows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { label ->
                            val isAction = label == "Cancel" || label == "Delete"
                            val tag = when (label) {
                                "Cancel" -> "pin_cancel"
                                "Delete" -> "pin_delete"
                                else -> "pin_digit_$label"
                            }
                            HalftoneFocusable(
                                onClick = {
                                    when (label) {
                                        "Cancel" -> onCancel()
                                        "Delete" -> backspace()
                                        else -> pushDigit(label[0])
                                    }
                                },
                                cornerRadius = 22.dp,
                                tinted = false,
                                motionMode = motionMode,
                                modifier = Modifier
                                    .size(width = 130.dp, height = 100.dp)
                                    .then(if (label == "1") Modifier.focusRequester(firstDigitRequester) else Modifier)
                                    .testTag(tag),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = if (isAction) HalftoneTypography.Figtree else HalftoneTypography.Literata,
                                        fontSize = if (isAction) 24.sp else 44.sp,
                                        color = palette.ink,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
