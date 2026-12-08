package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.ClockAndEdition
import io.github.ranjandas.halftone.core.ForecastData
import io.github.ranjandas.halftone.ui.components.HalftoneVectorIcon
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AMBIENT_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())

/**
 * Full-bleed burn-in-safe Ambient mode & DreamService screensaver content:
 * slow random nudge around center, 260sp tabular Literata clock, date, optional live weather line,
 * and subtle return hint.
 */
@Composable
fun AmbientOverlay(
    now: ZonedDateTime,
    h24: Boolean,
    unit: String,
    placeName: String,
    forecast: ForecastData?,
    showWeather: Boolean,
    nudgeDp: Pair<Int, Int>,
    showHint: Boolean = true,
    onAnyInteraction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val clock = ClockAndEdition.clockParts(now.hour, now.minute, h24)
    val colonVisible = (now.second % 2) == 0
    val formattedDate = now.format(AMBIENT_DATE_FORMATTER)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(showHint) {
        if (showHint) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.paper.copy(alpha = 0.35f))
            .then(
                if (showHint) {
                    Modifier
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { ev ->
                            if (ev.type != KeyEventType.KeyDown || ev.nativeKeyEvent.repeatCount != 0) {
                                return@onPreviewKeyEvent false
                            }
                            when (ev.key) {
                                Key.VolumeUp, Key.VolumeDown, Key.VolumeMute -> false
                                else -> {
                                    onAnyInteraction()
                                    true
                                }
                            }
                        }
                } else {
                    Modifier
                },
            )
            .testTag("ambient_overlay"),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    translationX = nudgeDp.first.dp.toPx()
                    translationY = nudgeDp.second.dp.toPx()
                }
                .testTag("ambient_clock_block"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = clock.hours,
                    fontFamily = HalftoneTypography.Literata,
                    fontWeight = FontWeight.Light,
                    fontSize = 260.sp,
                    lineHeight = 221.sp,
                    letterSpacing = (-4).sp,
                    style = TextStyle(fontFeatureSettings = "tnum, lnum"),
                    color = palette.ink,
                )
                Text(
                    text = ":",
                    fontFamily = HalftoneTypography.Literata,
                    fontWeight = FontWeight.Light,
                    fontSize = 260.sp,
                    lineHeight = 221.sp,
                    color = palette.ink,
                    modifier = Modifier.alpha(if (colonVisible) 1f else 0.12f),
                )
                Text(
                    text = clock.minutes,
                    fontFamily = HalftoneTypography.Literata,
                    fontWeight = FontWeight.Light,
                    fontSize = 260.sp,
                    lineHeight = 221.sp,
                    letterSpacing = (-4).sp,
                    style = TextStyle(fontFeatureSettings = "tnum, lnum"),
                    color = palette.ink,
                )
                if (clock.suffix.isNotEmpty()) {
                    Text(
                        text = " ${clock.suffix}",
                        fontFamily = HalftoneTypography.Figtree,
                        fontWeight = FontWeight.Light,
                        fontSize = 60.sp,
                        color = palette.soft,
                        modifier = Modifier.padding(bottom = 26.dp),
                    )
                }
            }

            Text(
                text = formattedDate,
                fontFamily = HalftoneTypography.Literata,
                fontWeight = FontWeight.Normal,
                fontSize = 48.sp,
                color = palette.ink,
                modifier = Modifier.testTag("ambient_date"),
            )

            if (showWeather && forecast != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("ambient_weather"),
                ) {
                    HalftoneVectorIcon(
                        key = forecast.i,
                        tint = palette.c3,
                        modifier = Modifier.size(48.dp),
                    )
                    Text(
                        text = "${ClockAndEdition.temperature(forecast.t.toDouble(), unit)} · ${forecast.c} in $placeName",
                        fontSize = 34.sp,
                        color = palette.soft,
                    )
                }
            }
        }

        if (showHint) {
            Text(
                text = "Ambient mode · press any button to return",
                fontSize = 22.sp,
                color = palette.soft,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 60.dp)
                    .testTag("ambient_hint"),
            )
        }
    }
}
