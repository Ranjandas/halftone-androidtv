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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.PlaceResult
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.components.HalftoneVectorIcon
import io.github.ranjandas.halftone.ui.components.rememberTileIconColor
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import kotlinx.coroutines.launch

@Composable
fun PlacePickerOverlay(
    currentPlaceName: String,
    motionMode: MotionMode,
    onSearch: suspend (String) -> List<PlaceResult>,
    onDetect: suspend () -> PlaceResult,
    onPickPlace: (PlaceResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlaceResult>>(emptyList()) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var focusResultSeq by remember { mutableIntStateOf(0) }
    var modalHasFocus by remember { mutableStateOf(false) }

    val inputFocusRequester = remember { FocusRequester() }
    val searchBtnFocusRequester = remember { FocusRequester() }
    val firstResultFocusRequester = remember { FocusRequester() }
    val detectFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    // Request focus on the first result AFTER Compose has recomposed the result rows.
    LaunchedEffect(focusResultSeq, results) {
        if (focusResultSeq > 0 && results.isNotEmpty()) {
            keyboardController?.hide()
            runCatching { firstResultFocusRequester.requestFocus() }
        }
    }

    fun triggerSearch() {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            results = emptyList()
            statusMsg = "Type a town or city first."
            return
        }
        keyboardController?.hide()
        statusMsg = "Searching…"
        results = emptyList()
        scope.launch {
            runCatching { onSearch(trimmed) }
                .onSuccess { list ->
                    results = list
                    statusMsg = if (list.isEmpty()) "Nothing found for “$trimmed”." else null
                    if (list.isNotEmpty()) {
                        focusResultSeq++
                    } else {
                        runCatching { searchBtnFocusRequester.requestFocus() }
                    }
                }
                .onFailure {
                    results = emptyList()
                    statusMsg = "Couldn't search. Check the TV's internet connection."
                    runCatching { searchBtnFocusRequester.requestFocus() }
                }
        }
    }

    fun triggerDetect() {
        keyboardController?.hide()
        statusMsg = "Looking up your internet address…"
        results = emptyList()
        scope.launch {
            runCatching { onDetect() }
                .onSuccess { found ->
                    results = listOf(found)
                    statusMsg = null
                    focusResultSeq++
                }
                .onFailure {
                    results = emptyList()
                    statusMsg = "Couldn't detect a location. Search for your town instead."
                    runCatching { detectFocusRequester.requestFocus() }
                }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.dim)
            .onFocusChanged { modalHasFocus = it.hasFocus }
            .onPreviewKeyEvent { keyEvent ->
                // Safety net: if the soft keyboard closed with Back and left no control focused,
                // any D-pad arrow key immediately restores focus to the first result or Search.
                val isDpad = keyEvent.key == Key.DirectionDown ||
                    keyEvent.key == Key.DirectionUp ||
                    keyEvent.key == Key.DirectionLeft ||
                    keyEvent.key == Key.DirectionRight
                if (keyEvent.type == KeyEventType.KeyDown && isDpad && !modalHasFocus) {
                    val target = if (results.isNotEmpty()) firstResultFocusRequester else searchBtnFocusRequester
                    runCatching { target.requestFocus() }.isSuccess
                } else {
                    false
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .padding(top = 120.dp)
                .width(1000.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .padding(48.dp)
                .testTag("place_picker_modal"),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Weather location",
                    fontFamily = HalftoneTypography.Literata,
                    fontSize = 56.sp,
                    color = palette.ink,
                )
                Text(
                    text = "Now: $currentPlaceName",
                    fontSize = 26.sp,
                    color = palette.soft,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.card)
                        .border(2.dp, palette.rule, RoundedCornerShape(999.dp))
                        .padding(horizontal = 32.dp, vertical = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Type a town or city, then OK",
                            fontSize = 30.sp,
                            color = palette.soft,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = HalftoneTypography.Figtree,
                            fontSize = 30.sp,
                            color = palette.ink,
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(inputFocusRequester)
                            .focusProperties {
                                right = searchBtnFocusRequester
                                down = if (results.isNotEmpty()) firstResultFocusRequester else detectFocusRequester
                            }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionDown) {
                                    keyboardController?.hide()
                                    val target = if (results.isNotEmpty()) firstResultFocusRequester else detectFocusRequester
                                    runCatching { target.requestFocus() }.isSuccess
                                } else {
                                    false
                                }
                            }
                            .testTag("place_query_input"),
                    )
                }

                HalftoneFocusable(
                    onClick = { triggerSearch() },
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier
                        .focusRequester(searchBtnFocusRequester)
                        .focusProperties {
                            left = inputFocusRequester
                            down = if (results.isNotEmpty()) firstResultFocusRequester else detectFocusRequester
                        }
                        .testTag("place_search_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HalftoneVectorIcon(
                            key = "search",
                            tint = rememberTileIconColor(palette.accent),
                            modifier = Modifier.size(28.dp),
                        )
                        Text(text = "Search", fontSize = 26.sp, color = palette.ink)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 388.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val msg = statusMsg
                if (msg != null) {
                    Text(
                        text = msg,
                        fontSize = 26.sp,
                        color = palette.soft,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                } else {
                    results.forEachIndexed { idx, place ->
                        HalftoneFocusable(
                            onClick = { onPickPlace(place) },
                            accentColor = palette.processColor(idx),
                            cornerRadius = 20.dp,
                            tinted = true,
                            motionMode = motionMode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (idx == 0) Modifier.focusRequester(firstResultFocusRequester) else Modifier)
                                .testTag("place_result_$idx"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(
                                    text = place.name,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.ink,
                                )
                                if (place.detail.isNotEmpty()) {
                                    Text(
                                        text = place.detail,
                                        fontSize = 22.sp,
                                        color = palette.soft,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HalftoneFocusable(
                    onClick = { triggerDetect() },
                    cornerRadius = 999.dp,
                    tinted = false,
                    motionMode = motionMode,
                    modifier = Modifier
                        .focusRequester(detectFocusRequester)
                        .testTag("place_detect_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HalftoneVectorIcon(
                            key = "pin",
                            tint = rememberTileIconColor(palette.accent),
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "Detect from internet address",
                            fontSize = 26.sp,
                            color = palette.ink,
                        )
                    }
                }

                HalftoneFocusable(
                    onClick = onClose,
                    fillOverride = palette.ink,
                    contentColorOverride = palette.paper,
                    cornerRadius = 999.dp,
                    motionMode = motionMode,
                    modifier = Modifier.testTag("place_done_btn"),
                ) {
                    Text(
                        text = "Done",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp),
                    )
                }
            }

            Text(
                text = "OK searches or selects · Back hides keyboard / closes",
                fontSize = 20.sp,
                color = palette.soft,
                modifier = Modifier.testTag("place_remote_hints"),
            )
        }
    }
}
