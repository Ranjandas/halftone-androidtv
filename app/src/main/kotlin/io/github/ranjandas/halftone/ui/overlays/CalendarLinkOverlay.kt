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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.CalendarLogic
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

@Composable
fun CalendarLinkOverlay(
    currentUrl: String?,
    motionMode: MotionMode,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    var urlText by remember(currentUrl) { mutableStateOf(currentUrl.orEmpty()) }
    var errorMsg by remember { mutableStateOf("") }
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    fun submitSave() {
        val raw = urlText.trim()
        if (raw.isEmpty()) {
            errorMsg = ""
            onSave("")
            return
        }
        val normalized = CalendarLogic.calendarUrl(raw)
        if (normalized.isEmpty()) {
            errorMsg = "That doesn't look like a web link. It should start with https:// or webcal://"
            return
        }
        errorMsg = ""
        onSave(normalized)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.dim),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .padding(top = 160.dp)
                .width(1200.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .padding(48.dp)
                .testTag("calendar_link_modal"),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Text(
                text = "Calendar line",
                fontFamily = HalftoneTypography.Literata,
                fontSize = 56.sp,
                color = palette.ink,
            )

            Text(
                text = buildAnnotatedString {
                    append("Shows today's next event in the morning edition. Paste a private iCal link, such as Google Calendar's ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append("Secret address in iCal format")
                    }
                    append(". Repeating events aren't shown yet.")
                },
                fontSize = 26.sp,
                color = palette.soft,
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
                if (urlText.isEmpty()) {
                    Text(
                        text = "https://… .ics",
                        fontSize = 26.sp,
                        color = palette.soft,
                    )
                }
                BasicTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        if (errorMsg.isNotEmpty()) errorMsg = ""
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = HalftoneTypography.Figtree,
                        fontSize = 26.sp,
                        color = palette.ink,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitSave() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .testTag("calendar_url_input"),
                )
            }

            Text(
                text = errorMsg,
                fontSize = 24.sp,
                color = palette.soft,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .testTag("calendar_error"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HalftoneFocusable(
                    onClick = onRemove,
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("calendar_remove"),
                ) {
                    Text(
                        text = "Remove",
                        fontSize = 26.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                    )
                }

                HalftoneFocusable(
                    onClick = onClose,
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("calendar_cancel"),
                ) {
                    Text(
                        text = "Cancel",
                        fontSize = 26.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                    )
                }

                HalftoneFocusable(
                    onClick = { submitSave() },
                    fillOverride = palette.ink,
                    contentColorOverride = palette.paper,
                    cornerRadius = 999.dp,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("calendar_save"),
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
