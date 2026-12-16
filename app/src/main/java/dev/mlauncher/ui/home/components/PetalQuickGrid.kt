package dev.mlauncher.ui.home.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mlauncher.data.apps.AppInfo
import dev.mlauncher.data.apps.HomeDefaultsResolver
import dev.mlauncher.ui.theme.LocalMLauncherPalette

private val PetalShapes = listOf(
    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 6.dp),
    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 24.dp),
    RoundedCornerShape(topStart = 24.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
    RoundedCornerShape(topStart = 6.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
)

/**
 * 2x2 grid of asymmetrically rounded petal tiles for instant app shortcuts.
 */
@Composable
fun PetalQuickGrid(
    apps: List<AppInfo>,
    onLaunchApp: (AppInfo) -> Unit,
    onReassignSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PetalSlotTile(
                app = apps.getOrNull(0),
                color = palette.petalSlotAccents[0],
                inkColor = palette.petalSlotInks[0],
                shape = PetalShapes[0],
                onLaunch = { apps.getOrNull(0)?.let(onLaunchApp) },
                onLongClick = { onReassignSlot(0) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            PetalSlotTile(
                app = apps.getOrNull(1),
                color = palette.petalSlotAccents[1],
                inkColor = palette.petalSlotInks[1],
                shape = PetalShapes[1],
                onLaunch = { apps.getOrNull(1)?.let(onLaunchApp) },
                onLongClick = { onReassignSlot(1) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PetalSlotTile(
                app = apps.getOrNull(2),
                color = palette.petalSlotAccents[2],
                inkColor = palette.petalSlotInks[2],
                shape = PetalShapes[2],
                onLaunch = { apps.getOrNull(2)?.let(onLaunchApp) },
                onLongClick = { onReassignSlot(2) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            PetalSlotTile(
                app = apps.getOrNull(3),
                color = palette.petalSlotAccents[3],
                inkColor = palette.petalSlotInks[3],
                shape = PetalShapes[3],
                onLaunch = { apps.getOrNull(3)?.let(onLaunchApp) },
                onLongClick = { onReassignSlot(3) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PetalSlotTile(
    app: AppInfo?,
    color: Color,
    inkColor: Color,
    shape: Shape,
    onLaunch: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = app?.let { HomeDefaultsResolver.toMonogram(it.label) } ?: "+"

    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
            .combinedClickable(
                onClick = {
                    if (app != null) onLaunch() else onLongClick()
                },
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
            ),
            color = inkColor,
        )
    }
}
