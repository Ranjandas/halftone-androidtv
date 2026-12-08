package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

@Composable
fun TextPromptOverlay(
    title: String,
    initialValue: String,
    placeholder: String = "Name",
    maxLength: Int = 40,
    externalMessage: String? = null,
    onTextChanged: () -> Unit = {},
    motionMode: MotionMode,
    onSubmit: (String) -> String?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    var text by remember(title, initialValue) { mutableStateOf(initialValue.take(maxLength)) }
    var errorMsg by remember(title, initialValue) { mutableStateOf("") }
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(title, initialValue) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    fun handleSubmit() {
        val err = onSubmit(text)
        if (!err.isNullOrEmpty()) {
            errorMsg = err
        } else {
            errorMsg = ""
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.dim),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .padding(top = 200.dp)
                .width(1000.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .padding(48.dp)
                .testTag("text_prompt_modal"),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Text(
                text = title,
                fontFamily = HalftoneTypography.Literata,
                fontSize = 56.sp,
                color = palette.ink,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.card)
                    .border(2.dp, palette.rule, RoundedCornerShape(999.dp))
                    .padding(horizontal = 32.dp, vertical = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 30.sp,
                        color = palette.soft,
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { next ->
                        text = next.take(maxLength)
                        if (errorMsg.isNotEmpty()) errorMsg = ""
                        onTextChanged()
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = HalftoneTypography.Figtree,
                        fontSize = 30.sp,
                        color = palette.ink,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { handleSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .testTag("text_prompt_input"),
                )
            }

            val displayedStatus = externalMessage?.takeIf { it.isNotEmpty() } ?: errorMsg
            Text(
                text = displayedStatus,
                fontSize = 24.sp,
                color = palette.soft,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .testTag("text_prompt_error"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HalftoneFocusable(
                    onClick = onCancel,
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("text_prompt_cancel"),
                ) {
                    Text(
                        text = "Cancel",
                        fontSize = 26.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                    )
                }

                HalftoneFocusable(
                    onClick = { handleSubmit() },
                    fillOverride = palette.ink,
                    contentColorOverride = palette.paper,
                    cornerRadius = 999.dp,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("text_prompt_save"),
                ) {
                    Text(
                        text = "Save",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}
