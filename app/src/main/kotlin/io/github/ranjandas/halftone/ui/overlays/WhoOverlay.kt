package io.github.ranjandas.halftone.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ranjandas.halftone.core.MotionMode
import io.github.ranjandas.halftone.core.ProfileInfo
import io.github.ranjandas.halftone.ui.components.HalftoneFocusable
import io.github.ranjandas.halftone.ui.home.ProfileAvatarCircle
import io.github.ranjandas.halftone.ui.home.profileInkColor
import io.github.ranjandas.halftone.ui.theme.HalftoneTypography
import io.github.ranjandas.halftone.ui.theme.LocalHalftonePalette

@Composable
fun WhoOverlay(
    profiles: List<ProfileInfo>,
    currentProfileId: String,
    motionMode: MotionMode,
    onSelectProfile: (ProfileInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHalftonePalette.current
    val initialFocusRequester = remember { FocusRequester() }
    val focusedId = remember(profiles, currentProfileId) {
        profiles.firstOrNull { it.id == currentProfileId }?.id ?: profiles.firstOrNull()?.id
    }

    LaunchedEffect(focusedId) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.paper.copy(alpha = 0.94f))
            .testTag("who_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(64.dp),
        ) {
            Text(
                text = "Who's watching?",
                fontFamily = HalftoneTypography.Literata,
                fontSize = 72.sp,
                color = palette.ink,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                profiles.forEach { profile ->
                    HalftoneFocusable(
                        onClick = { onSelectProfile(profile) },
                        accentColor = profileInkColor(profile.ink, palette.isDark),
                        cornerRadius = 28.dp,
                        tinted = false,
                        selected = profile.id == currentProfileId,
                        motionMode = motionMode,
                        modifier = Modifier
                            .then(if (profile.id == focusedId) Modifier.focusRequester(initialFocusRequester) else Modifier)
                            .testTag("who_profile_${profile.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            ProfileAvatarCircle(profile = profile, sizeDp = 150)
                            Text(
                                text = profile.name,
                                fontSize = 34.sp,
                                color = palette.ink,
                            )
                        }
                    }
                }
            }
        }
    }
}
