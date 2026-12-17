package dev.mlauncher.ui.home.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mlauncher.R
import dev.mlauncher.data.prefs.HeroArtworkRotator
import dev.mlauncher.data.prefs.HomeWidgetId
import dev.mlauncher.data.prefs.LauncherThemeMode
import dev.mlauncher.data.system.WallpaperColorSeed
import dev.mlauncher.ui.theme.LauncherThemeCatalog
import dev.mlauncher.ui.theme.LocalMLauncherPalette
import kotlinx.coroutines.awaitCancellation
import kotlin.math.roundToInt

/**
 * Full-screen minimalist Home Settings page with live theme previews and widget visibility toggles.
 */
@Composable
fun SettingsScreen(
    selectedTheme: LauncherThemeMode,
    wallpaperSeed: WallpaperColorSeed?,
    hiddenWidgets: Set<HomeWidgetId>,
    wallpaperBlurDp: Float,
    artworkBlurDp: Float,
    dynamicArtworkEnabled: Boolean,
    artworkIntervalMinutes: Int,
    screenTimeEnabled: Boolean,
    showScreenTimeOnLeftPage: Boolean,
    musicPlayerEnabled: Boolean,
    musicDynamicColorEnabled: Boolean,
    hasMediaAccess: Boolean,
    onSelectTheme: (LauncherThemeMode) -> Unit,
    onSetWidgetVisibility: (HomeWidgetId, Boolean) -> Unit,
    onWallpaperBlurChange: (Float) -> Unit,
    onArtworkBlurChange: (Float) -> Unit,
    onDynamicArtworkEnabledChange: (Boolean) -> Unit,
    onArtworkIntervalMinutesChange: (Int) -> Unit,
    onScreenTimeEnabledChange: (Boolean) -> Unit,
    onShowScreenTimeOnLeftPageChange: (Boolean) -> Unit,
    onMusicPlayerEnabledChange: (Boolean) -> Unit,
    onMusicDynamicColorEnabledChange: (Boolean) -> Unit,
    onOpenMediaAccessSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    BackHandler(onBack = onClose)

    Surface(
        color = palette.background,
        contentColor = palette.textPrimary,
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) { awaitCancellation() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.navigate_back),
                        tint = palette.textPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.home_settings_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.textPrimary,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "themes_section") {
                    ThemesSection(
                        selectedTheme = selectedTheme,
                        wallpaperSeed = wallpaperSeed,
                        onSelectTheme = onSelectTheme,
                    )
                }

                item(key = "personalization_section") {
                    PersonalizationSection(
                        wallpaperBlurDp = wallpaperBlurDp,
                        artworkBlurDp = artworkBlurDp,
                        onWallpaperBlurChange = onWallpaperBlurChange,
                        onArtworkBlurChange = onArtworkBlurChange,
                    )
                }

                item(key = "dynamic_artwork_section") {
                    DynamicArtworkSection(
                        enabled = dynamicArtworkEnabled,
                        intervalMinutes = artworkIntervalMinutes,
                        onEnabledChange = onDynamicArtworkEnabledChange,
                        onIntervalChange = onArtworkIntervalMinutesChange,
                    )
                }

                item(key = "screen_time_section") {
                    ScreenTimeSection(
                        screenTimeEnabled = screenTimeEnabled,
                        showOnLeftPage = showScreenTimeOnLeftPage,
                        onScreenTimeEnabledChange = onScreenTimeEnabledChange,
                        onShowOnLeftPageChange = onShowScreenTimeOnLeftPageChange,
                    )
                }

                item(key = "music_player_section") {
                    MusicPlayerSection(
                        musicPlayerEnabled = musicPlayerEnabled,
                        musicDynamicColorEnabled = musicDynamicColorEnabled,
                        hasMediaAccess = hasMediaAccess,
                        onMusicPlayerEnabledChange = onMusicPlayerEnabledChange,
                        onMusicDynamicColorEnabledChange = onMusicDynamicColorEnabledChange,
                        onOpenMediaAccessSettings = onOpenMediaAccessSettings,
                    )
                }

                item(key = "widgets_section") {
                    WidgetsSection(
                        hiddenWidgets = hiddenWidgets,
                        onSetWidgetVisibility = onSetWidgetVisibility,
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemesSection(
    selectedTheme: LauncherThemeMode,
    wallpaperSeed: WallpaperColorSeed?,
    onSelectTheme: (LauncherThemeMode) -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    val themes = remember { LauncherThemeMode.entries }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.settings_appearance_heading),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (rowIndex in themes.indices step 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemePreviewCard(
                        mode = themes[rowIndex],
                        isSelected = themes[rowIndex] == selectedTheme,
                        wallpaperSeed = wallpaperSeed,
                        onClick = { onSelectTheme(themes[rowIndex]) },
                        modifier = Modifier.weight(1f),
                    )
                    if (rowIndex + 1 < themes.size) {
                        ThemePreviewCard(
                            mode = themes[rowIndex + 1],
                            isSelected = themes[rowIndex + 1] == selectedTheme,
                            wallpaperSeed = wallpaperSeed,
                            onClick = { onSelectTheme(themes[rowIndex + 1]) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: LauncherThemeMode,
    isSelected: Boolean,
    wallpaperSeed: WallpaperColorSeed?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePalette = LocalMLauncherPalette.current
    val preview = remember(mode, wallpaperSeed) {
        LauncherThemeCatalog.resolvePalette(mode, wallpaperSeed)
    }
    val border = if (isSelected) {
        BorderStroke(2.dp, activePalette.accentPrimary)
    } else {
        BorderStroke(1.dp, activePalette.subtleStroke)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = activePalette.surfaceCard,
        border = border,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Miniature visual theme swatch reflecting actual surface, card, and accent colors
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(preview.background)
                    .padding(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(preview.surfaceCard)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(preview.textPrimary.copy(alpha = 0.85f)),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(preview.accentPrimary),
                            )
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(preview.accentSecondary),
                            )
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(preview.accentTertiary),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .background(preview.batteryHealthyFill),
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = activePalette.accentPrimary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = mode.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = activePalette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = activePalette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PersonalizationSection(
    wallpaperBlurDp: Float,
    artworkBlurDp: Float,
    onWallpaperBlurChange: (Float) -> Unit,
    onArtworkBlurChange: (Float) -> Unit,
) {
    val palette = LocalMLauncherPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.settings_personalization_heading),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.subtleStroke),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                BlurSliderRow(
                    title = stringResource(R.string.settings_wallpaper_blur_title),
                    description = stringResource(R.string.settings_wallpaper_blur_desc),
                    valueDp = wallpaperBlurDp,
                    onValueChange = onWallpaperBlurChange,
                )

                HorizontalDivider(
                    color = palette.subtleStroke,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )

                BlurSliderRow(
                    title = stringResource(R.string.settings_artwork_blur_title),
                    description = stringResource(R.string.settings_artwork_blur_desc),
                    valueDp = artworkBlurDp,
                    onValueChange = onArtworkBlurChange,
                )
            }
        }
    }
}

@Composable
private fun BlurSliderRow(
    title: String,
    description: String,
    valueDp: Float,
    onValueChange: (Float) -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    val clamped = valueDp.coerceIn(0f, 30f)
    val roundedDp = clamped.roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.textPrimary,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (roundedDp > 0) {
                    palette.accentPrimary.copy(alpha = 0.16f)
                } else {
                    palette.surfaceElevated
                },
            ) {
                Text(
                    text = "$roundedDp dp",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (roundedDp > 0) palette.accentPrimary else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Slider(
            value = clamped,
            onValueChange = { raw ->
                val snapped = raw.roundToInt().toFloat().coerceIn(0f, 30f)
                if (snapped != roundedDp.toFloat()) {
                    onValueChange(snapped)
                }
            },
            valueRange = 0f..30f,
            colors = SliderDefaults.colors(
                thumbColor = palette.accentPrimary,
                activeTrackColor = palette.accentPrimary,
                inactiveTrackColor = palette.surfaceElevated,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DynamicArtworkSection(
    enabled: Boolean,
    intervalMinutes: Int,
    onEnabledChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    val intervalSteps = HeroArtworkRotator.INTERVAL_STEPS_MINUTES
    val currentStepIndex = remember(intervalMinutes) {
        HeroArtworkRotator.intervalIndexForMinutes(intervalMinutes)
    }
    val intervalLabel = remember(intervalMinutes) {
        HeroArtworkRotator.formatInterval(intervalMinutes)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.settings_dynamic_artwork_heading),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.subtleStroke),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEnabledChange(!enabled) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_dynamic_artwork_enable_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_dynamic_artwork_enable_desc),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = onEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = palette.accentPrimary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceElevated,
                            uncheckedBorderColor = palette.subtleStroke,
                        ),
                    )
                }

                HorizontalDivider(
                    color = palette.subtleStroke,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_dynamic_artwork_interval_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = stringResource(R.string.settings_dynamic_artwork_interval_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (enabled) {
                                palette.accentPrimary.copy(alpha = 0.16f)
                            } else {
                                palette.surfaceElevated
                            },
                        ) {
                            Text(
                                text = intervalLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (enabled) palette.accentPrimary else palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Slider(
                        value = currentStepIndex.toFloat(),
                        onValueChange = { raw ->
                            val nextIndex = raw.roundToInt().coerceIn(0, intervalSteps.lastIndex)
                            if (nextIndex != currentStepIndex) {
                                onIntervalChange(intervalSteps[nextIndex])
                            }
                        },
                        valueRange = 0f..intervalSteps.lastIndex.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentPrimary,
                            activeTrackColor = palette.accentPrimary,
                            inactiveTrackColor = palette.surfaceElevated,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenTimeSection(
    screenTimeEnabled: Boolean,
    showOnLeftPage: Boolean,
    onScreenTimeEnabledChange: (Boolean) -> Unit,
    onShowOnLeftPageChange: (Boolean) -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    val effectiveLeftPage = screenTimeEnabled && showOnLeftPage

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.settings_screen_time_heading),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.subtleStroke),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onScreenTimeEnabledChange(!screenTimeEnabled) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_screen_time_enable_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_screen_time_enable_desc),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = screenTimeEnabled,
                        onCheckedChange = onScreenTimeEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = palette.accentPrimary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceElevated,
                            uncheckedBorderColor = palette.subtleStroke,
                        ),
                    )
                }

                HorizontalDivider(
                    color = palette.subtleStroke,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = screenTimeEnabled) {
                            onShowOnLeftPageChange(!showOnLeftPage)
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_screen_time_left_page_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (screenTimeEnabled) {
                                palette.textPrimary
                            } else {
                                palette.textSecondary.copy(alpha = 0.6f)
                            },
                        )
                        Text(
                            text = if (screenTimeEnabled) {
                                stringResource(R.string.settings_screen_time_left_page_desc)
                            } else {
                                "Enable Screen Time above to use the left page"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = if (screenTimeEnabled) {
                                palette.textSecondary
                            } else {
                                palette.textSecondary.copy(alpha = 0.55f)
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = effectiveLeftPage,
                        onCheckedChange = onShowOnLeftPageChange,
                        enabled = screenTimeEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = palette.accentPrimary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceElevated,
                            uncheckedBorderColor = palette.subtleStroke,
                            disabledCheckedThumbColor = palette.textSecondary.copy(alpha = 0.5f),
                            disabledCheckedTrackColor = palette.surfaceElevated.copy(alpha = 0.5f),
                            disabledUncheckedThumbColor = palette.textSecondary.copy(alpha = 0.4f),
                            disabledUncheckedTrackColor = palette.surfaceElevated.copy(alpha = 0.4f),
                            disabledUncheckedBorderColor = palette.subtleStroke,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicPlayerSection(
    musicPlayerEnabled: Boolean,
    musicDynamicColorEnabled: Boolean,
    hasMediaAccess: Boolean,
    onMusicPlayerEnabledChange: (Boolean) -> Unit,
    onMusicDynamicColorEnabledChange: (Boolean) -> Unit,
    onOpenMediaAccessSettings: () -> Unit,
) {
    val palette = LocalMLauncherPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.settings_music_player_heading),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.subtleStroke),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMusicPlayerEnabledChange(!musicPlayerEnabled) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_music_player_enable_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_music_player_enable_desc),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = musicPlayerEnabled,
                        onCheckedChange = onMusicPlayerEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = palette.accentPrimary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceElevated,
                            uncheckedBorderColor = palette.subtleStroke,
                        ),
                    )
                }

                HorizontalDivider(
                    color = palette.subtleStroke,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMusicDynamicColorEnabledChange(!musicDynamicColorEnabled) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_music_dynamic_color_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_music_dynamic_color_desc),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = musicDynamicColorEnabled,
                        onCheckedChange = onMusicDynamicColorEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = palette.accentPrimary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceElevated,
                            uncheckedBorderColor = palette.subtleStroke,
                        ),
                    )
                }

                HorizontalDivider(
                    color = palette.subtleStroke,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_media_access_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = if (hasMediaAccess) {
                                    stringResource(R.string.settings_media_access_granted_desc)
                                } else {
                                    stringResource(R.string.settings_media_access_denied_desc)
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (hasMediaAccess) {
                                palette.accentSecondary.copy(alpha = 0.16f)
                            } else {
                                palette.accentPrimary.copy(alpha = 0.16f)
                            },
                        ) {
                            Text(
                                text = if (hasMediaAccess) "Granted" else "Not Granted",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (hasMediaAccess) {
                                    palette.accentSecondary
                                } else {
                                    palette.accentPrimary
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (!hasMediaAccess) {
                        Button(
                            onClick = onOpenMediaAccessSettings,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentPrimary,
                                contentColor = palette.inkOnAccent,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_media_access_button),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetsSection(
    hiddenWidgets: Set<HomeWidgetId>,
    onSetWidgetVisibility: (HomeWidgetId, Boolean) -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    val widgets = remember { HomeWidgetId.entries }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.settings_widgets_heading),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.subtleStroke),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                widgets.forEachIndexed { index, widget ->
                    val visible = widget !in hiddenWidgets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetWidgetVisibility(widget, !visible) }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = widget.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = widget.description,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Switch(
                            checked = visible,
                            onCheckedChange = { checked -> onSetWidgetVisibility(widget, checked) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = palette.accentPrimary,
                                uncheckedThumbColor = palette.textSecondary,
                                uncheckedTrackColor = palette.surfaceElevated,
                                uncheckedBorderColor = palette.subtleStroke,
                            ),
                        )
                    }

                    if (index < widgets.lastIndex) {
                        HorizontalDivider(
                            color = palette.subtleStroke,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }
            }
        }
    }
}
