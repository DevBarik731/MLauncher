package dev.mlauncher.ui.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mlauncher.R
import dev.mlauncher.data.system.AppUsageStat
import dev.mlauncher.data.system.LeftPageScreenTimeState
import dev.mlauncher.data.system.ScreenTimeFormatter
import dev.mlauncher.ui.theme.LocalMLauncherPalette
import kotlin.math.ceil

/**
 * Fixed left-page Screen Time widget card displaying today's total, yesterday comparison,
 * hourly usage distribution, and top 5 apps using app-tray letter tiles.
 */
@Composable
fun LeftScreenTimePage(
    state: LeftPageScreenTimeState,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceCard),
        ) {
            if (!state.hasPermission) {
                PermissionPromptContent(
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                val yesterdayDelta = remember(state.todayMinutes, state.yesterdayMinutes) {
                    ScreenTimeFormatter.formatDeltaVsYesterday(
                        todayMinutes = state.todayMinutes,
                        yesterdayMinutes = state.yesterdayMinutes,
                    )
                }
                val peakHourlyMinutes = remember(state.hourlyMinutesToday) {
                    state.hourlyMinutesToday.maxOrNull() ?: 0L
                }
                val totalAppMillis = remember(state.topAppsToday, state.todayMinutes) {
                    val sumTop = state.topAppsToday.sumOf { it.durationMillis }
                    maxOf(state.todayMinutes * 60_000L, sumTop, 1L)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // Header & Daily Overview
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.screen_time_label),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textSecondary,
                        )

                        Text(
                            text = ScreenTimeFormatter.formatMinutes(state.todayMinutes),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 42.sp,
                                lineHeight = 46.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.9).sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                        )

                        Text(
                            text = yesterdayDelta ?: "Yesterday's data unavailable",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = if (yesterdayDelta != null) {
                                palette.accentSecondary
                            } else {
                                palette.textSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Hourly Distribution inside subtle filled bento surface
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.surfaceElevated)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "HOURLY ACTIVITY",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 1.1.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.textSecondary,
                            )
                            Text(
                                text = if (peakHourlyMinutes > 0L) {
                                    "Peak ${ScreenTimeFormatter.formatMinutes(peakHourlyMinutes)}"
                                } else {
                                    "0m peak"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = palette.textSecondary,
                            )
                        }

                        HourlyUsageBarGraph(
                            hourlyMinutes = state.hourlyMinutesToday,
                            highBarColor = palette.accentPrimary,
                            mediumBarColor = palette.accentSecondary,
                            lowBarColor = palette.accentTertiary,
                            inactiveBarColor = palette.textSecondary.copy(alpha = 0.16f),
                            gridColor = palette.textSecondary.copy(alpha = 0.14f),
                            labelColor = palette.textSecondary.copy(alpha = 0.78f),
                            graphHeight = 96.dp,
                        )
                    }

                    // Top 5 Apps with app-tray style deterministic letter tiles
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "MOST USED TODAY",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.1.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textSecondary,
                        )

                        if (state.topAppsToday.isEmpty()) {
                            Text(
                                text = "No app activity recorded yet today.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = palette.textSecondary,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        } else {
                            val density = LocalDensity.current
                            val tileCornerRadius = remember(density) {
                                val px = with(density) { 12.dp.toPx() }
                                CornerRadius(px, px)
                            }
                            val initialTextStyle = MaterialTheme.typography.titleMedium.let { base ->
                                remember(base) {
                                    base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            val tileColors = palette.drawerTilePalette
                            val tileInks = palette.drawerTileInks

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                state.topAppsToday.forEachIndexed { index, appStat ->
                                    val colorIdx = remember(appStat.packageName, tileColors.size) {
                                        DrawerTypographicStyle.colorIndexForPackage(
                                            packageName = appStat.packageName,
                                            paletteSize = tileColors.size,
                                        )
                                    }
                                    val barColor = palette.textSlotAccents[index % palette.textSlotAccents.size]
                                    AppUsageLetterRow(
                                        app = appStat,
                                        totalUsageMillis = totalAppMillis,
                                        tileColor = tileColors[colorIdx],
                                        tileInk = tileInks[colorIdx],
                                        tileCornerRadius = tileCornerRadius,
                                        initialTextStyle = initialTextStyle,
                                        barColor = barColor,
                                        trackColor = palette.surfaceElevated,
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

@Composable
private fun PermissionPromptContent(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.screen_time_permission_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textPrimary,
        )
        Text(
            text = stringResource(R.string.screen_time_permission_body),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 19.sp,
            ),
            color = palette.textSecondary,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accentPrimary,
                contentColor = palette.inkOnAccent,
            ),
        ) {
            Text(
                text = stringResource(R.string.screen_time_grant_button),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun HourlyUsageBarGraph(
    hourlyMinutes: List<Long>,
    highBarColor: Color,
    mediumBarColor: Color,
    lowBarColor: Color,
    inactiveBarColor: Color,
    gridColor: Color,
    labelColor: Color,
    graphHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val maxMinuteRaw = remember(hourlyMinutes) { hourlyMinutes.maxOrNull() ?: 0L }
    val scaleMaxMinutes = remember(maxMinuteRaw) {
        when {
            maxMinuteRaw <= 30L -> 30L
            maxMinuteRaw <= 60L -> 60L
            else -> (ceil(maxMinuteRaw / 15.0).toLong() * 15L).coerceAtLeast(60L)
        }
    }
    val levelDenom = remember(maxMinuteRaw) { maxOf(maxMinuteRaw, 15L).toFloat() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(graphHeight),
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect,
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx(),
            )

            val count = 24
            val gapPx = 3.dp.toPx()
            val slotWidth = ((size.width - gapPx * (count - 1)) / count).coerceAtLeast(2f)
            val cornerPx = (slotWidth * 0.45f).coerceAtMost(4.dp.toPx())
            val minVisibleHeight = 2.5.dp.toPx()
            val denom = scaleMaxMinutes.toFloat().coerceAtLeast(1f)

            for (hour in 0 until count) {
                val minutes = hourlyMinutes.getOrElse(hour) { 0L }.coerceAtLeast(0L)
                val left = hour * (slotWidth + gapPx)
                if (minutes <= 0L) {
                    drawRoundRect(
                        color = inactiveBarColor,
                        topLeft = Offset(left, size.height - minVisibleHeight),
                        size = Size(slotWidth, minVisibleHeight),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                } else {
                    val fraction = (minutes.toFloat() / denom).coerceIn(0f, 1f)
                    val barHeight = (size.height * fraction).coerceAtLeast(4.dp.toPx())
                    val levelRatio = (minutes.toFloat() / levelDenom).coerceIn(0f, 1f)
                    val resolvedColor = when {
                        levelRatio >= 0.65f -> highBarColor
                        levelRatio >= 0.30f -> mediumBarColor
                        else -> lowBarColor
                    }
                    drawRoundRect(
                        color = resolvedColor,
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(slotWidth, barHeight),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val tickStyle = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                fontFeatureSettings = "tnum",
            )
            Text(text = "12a", style = tickStyle, color = labelColor)
            Text(text = "6a", style = tickStyle, color = labelColor)
            Text(text = "12p", style = tickStyle, color = labelColor)
            Text(text = "6p", style = tickStyle, color = labelColor)
            Text(text = "12a", style = tickStyle, color = labelColor)
        }
    }
}

@Composable
private fun AppUsageLetterRow(
    app: AppUsageStat,
    totalUsageMillis: Long,
    tileColor: Color,
    tileInk: Color,
    tileCornerRadius: CornerRadius,
    initialTextStyle: androidx.compose.ui.text.TextStyle,
    barColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val initial = remember(app.appName) {
        DrawerTypographicStyle.initialLetter(app.appName)
    }
    val durationLabel = remember(app.durationMillis) {
        ScreenTimeFormatter.formatDurationMillis(app.durationMillis)
    }
    val fraction = remember(app.durationMillis, totalUsageMillis) {
        if (app.durationMillis <= 0L || totalUsageMillis <= 0L) {
            0f
        } else {
            (app.durationMillis.toFloat() / totalUsageMillis.toFloat()).coerceIn(0.03f, 1f)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .drawBehind {
                    drawRoundRect(
                        color = tileColor,
                        cornerRadius = tileCornerRadius,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = initialTextStyle,
                color = tileInk,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$durationLabel · ${app.percentageOfTotal}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(trackColor),
            ) {
                if (fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(barColor),
                    )
                }
            }
        }
    }
}
