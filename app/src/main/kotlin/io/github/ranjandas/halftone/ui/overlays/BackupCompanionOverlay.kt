package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.components.QrCodeView
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

@Composable
fun BackupCompanionOverlay(
    sessionUrl: String?,
    statusMessage: String?,
    errorMessage: String?,
    motionMode: MotionMode,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val buttonFocusRequester = remember { FocusRequester() }

    LaunchedEffect(sessionUrl, errorMessage) {
        runCatching { buttonFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.dim),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(1120.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(palette.paper)
                .border(2.dp, palette.rule, RoundedCornerShape(32.dp))
                .padding(48.dp)
                .testTag("backup_companion_modal"),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Text(
                text = "Back up from a phone or computer",
                fontFamily = HalftoneTypography.Literata,
                fontSize = 52.sp,
                color = palette.ink,
            )

            Text(
                text = "Scan the QR code or open the address on the same Wi-Fi network. This link closes as soon as you leave this screen.",
                fontSize = 25.sp,
                color = palette.soft,
            )

            if (sessionUrl != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(palette.card)
                        .border(2.dp, palette.rule, RoundedCornerShape(24.dp))
                        .padding(32.dp),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QrCodeView(
                        content = sessionUrl,
                        sizeDp = 240.dp,
                        contentDescription = "QR code for local backup and restore",
                        modifier = Modifier.testTag("backup_qr_code"),
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = "Open on phone or computer",
                            fontSize = 22.sp,
                            color = palette.soft,
                        )
                        Text(
                            text = sessionUrl,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                            modifier = Modifier.testTag("backup_qr_url"),
                        )
                        Text(
                            text = statusMessage ?: "Waiting for your browser… You can download halftone-settings.json or upload one to restore.",
                            fontSize = 23.sp,
                            color = palette.soft,
                            modifier = Modifier.testTag("backup_qr_status"),
                        )
                    }
                }
            } else if (!errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(palette.card)
                        .border(2.dp, palette.rule, RoundedCornerShape(24.dp))
                        .padding(28.dp),
                ) {
                    Text(
                        text = errorMessage,
                        fontSize = 26.sp,
                        color = palette.ink,
                        modifier = Modifier.testTag("backup_qr_error"),
                    )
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
                        .focusRequester(buttonFocusRequester)
                        .testTag("backup_qr_done"),
                ) {
                    Text(
                        text = if (sessionUrl != null) "Done" else "Close",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}
