package dev.mlauncher.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mlauncher.R
import dev.mlauncher.data.system.ScreenTimeFormatter
import dev.mlauncher.data.system.ScreenTimeState
import dev.mlauncher.ui.theme.LocalMLauncherPalette

/**
 * Compact middle-left Screen Time card matching GreetingInfoCard's surface grammar.
 */
@Composable
fun ScreenTimeCard(
    state: ScreenTimeState,
    onRequestPermission: () -> Unit,
    onOpenDashboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val formattedDuration = remember(state.totalMinutes) {
        ScreenTimeFormatter.formatMinutes(state.totalMinutes)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surfaceCard)
            .clickable {
                if (state.hasPermission) {
                    onOpenDashboard()
                } else {
                    onRequestPermission()
                }
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = stringResource(R.string.screen_time_label),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 1.2.sp,
                ),
                color = palette.textSecondary,
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (state.hasPermission) {
                Text(
                    text = formattedDuration,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = stringResource(R.string.grant_usage_access),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.accentPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
