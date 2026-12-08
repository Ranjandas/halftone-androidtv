package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.data.AndroidAppEntry
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.icons.HalftoneIconPrinter
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

@Composable
fun AddAppsOverlay(
    addableApps: List<AndroidAppEntry>,
    iconPrinter: HalftoneIconPrinter,
    motionMode: MotionMode,
    onAddApp: (AndroidAppEntry) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val initialFocusRequester = remember { FocusRequester() }

    LaunchedEffect(addableApps.isEmpty()) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.dim),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .padding(top = 90.dp)
                .width(1400.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .padding(48.dp)
                .testTag("add_apps_modal"),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Add an app",
                    fontFamily = HalftoneTypography.Literata,
                    fontSize = 56.sp,
                    color = palette.ink,
                )
                Text(
                    text = "Apps installed on this TV",
                    fontSize = 26.sp,
                    color = palette.soft,
                )
            }

            if (addableApps.isEmpty()) {
                Text(
                    text = "Every installed app is on your row already.",
                    fontSize = 26.sp,
                    color = palette.soft,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .testTag("add_apps_empty"),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    addableApps.chunked(4).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            rowItems.forEachIndexed { colIdx, app ->
                                val idx = rowIdx * 4 + colIdx
                                HalftoneFocusable(
                                    onClick = { onAddApp(app) },
                                    accentColor = palette.processColor(idx),
                                    cornerRadius = 20.dp,
                                    tinted = true,
                                    motionMode = motionMode,
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (idx == 0) Modifier.focusRequester(initialFocusRequester) else Modifier)
                                        .testTag("add_app_${app.packageName}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val drawable = app.iconDrawable
                                        if (drawable != null) {
                                            val bmp = remember(app.packageName, drawable) {
                                                iconPrinter.getOriginalIcon(app.packageName, drawable)
                                            }
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                        }
                                        Text(
                                            text = app.label,
                                            fontSize = 26.sp,
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                HalftoneFocusable(
                    onClick = onClose,
                    fillOverride = palette.ink,
                    contentColorOverride = palette.paper,
                    cornerRadius = 999.dp,
                    motionMode = motionMode,
                    modifier = Modifier
                        .then(if (addableApps.isEmpty()) Modifier.focusRequester(initialFocusRequester) else Modifier)
                        .testTag("add_apps_done"),
                ) {
                    Text(
                        text = "Done",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}
