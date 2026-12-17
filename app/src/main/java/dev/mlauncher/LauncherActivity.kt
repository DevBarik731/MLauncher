package dev.mlauncher

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mlauncher.data.system.DefaultLauncherHelper
import dev.mlauncher.ui.LauncherViewModel
import dev.mlauncher.ui.home.HomeRoute
import dev.mlauncher.ui.theme.LauncherThemeCatalog
import dev.mlauncher.ui.theme.MLauncherTheme
import kotlin.math.roundToInt

class LauncherActivity : ComponentActivity() {

    private var lastAppliedWallpaperBlurPx: Int = -1

    private val viewModel: LauncherViewModel by viewModels {
        val container = (application as MLauncherApplication).container
        LauncherViewModel.Factory(
            appsRepository = container.installedAppsRepository,
            preferencesRepository = container.preferencesRepository,
            deviceStatusProvider = container.deviceStatusProvider,
            screenTimeRepository = container.screenTimeRepository,
            musicPlaybackRepository = container.musicPlaybackRepository,
            wallpaperThemeProvider = container.wallpaperThemeProvider,
        )
    }

    private val defaultHomeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.onLauncherResumed(DefaultLauncherHelper.isDefaultLauncher(this))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            val themeState by viewModel.themeUiState.collectAsStateWithLifecycle()
            val wallpaperBlurDp by viewModel.wallpaperBlurDp.collectAsStateWithLifecycle()
            val palette = remember(themeState.themeMode, themeState.wallpaperSeed) {
                LauncherThemeCatalog.resolvePalette(
                    mode = themeState.themeMode,
                    wallpaperSeed = themeState.wallpaperSeed,
                )
            }

            LaunchedEffect(wallpaperBlurDp) {
                applyWindowWallpaperBlur(wallpaperBlurDp)
            }

            LaunchedEffect(palette.isDark) {
                val barStyle = if (palette.isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            MLauncherTheme(palette = palette) {
                HomeRoute(
                    homeUiStateFlow = viewModel.homeUiState,
                    heroCardUiStateFlow = viewModel.heroCardUiState,
                    screenTimeStateFlow = viewModel.screenTimeState,
                    leftPageScreenTimeStateFlow = viewModel.leftPageScreenTimeState,
                    musicPlaybackStateFlow = viewModel.musicPlaybackState,
                    drawerUiStateFlow = viewModel.drawerUiState,
                    themeUiStateFlow = viewModel.themeUiState,
                    isSettingsOpenFlow = viewModel.isSettingsOpen,
                    hasLeftPageFlow = viewModel.hasLeftScreenTimePage,
                    screenTimeEnabledFlow = viewModel.screenTimeEnabled,
                    showScreenTimeOnLeftPageFlow = viewModel.showScreenTimeOnLeftPage,
                    musicPlayerEnabledFlow = viewModel.musicPlayerEnabled,
                    musicDynamicColorEnabledFlow = viewModel.musicDynamicColorEnabled,
                    hasMediaAccessFlow = viewModel.hasMediaListenerAccess,
                    homePageResetSignalFlow = viewModel.homePageResetSignal,
                    wallpaperBlurDpFlow = viewModel.wallpaperBlurDp,
                    searchQueryFlow = viewModel.searchQuery,
                    onOpenAppSheet = viewModel::openAppSheet,
                    onCloseAppSheet = viewModel::closeAppSheet,
                    onDrawerCloseSettled = viewModel::onDrawerCloseSettled,
                    onOpenSettings = viewModel::openSettings,
                    onCloseSettings = viewModel::closeSettings,
                    onSelectTheme = viewModel::setThemeMode,
                    onSetWidgetVisibility = viewModel::setWidgetVisibility,
                    onWallpaperBlurChange = viewModel::setWallpaperBlurDp,
                    onArtworkBlurChange = viewModel::setArtworkBlurDp,
                    onDynamicArtworkEnabledChange = viewModel::setDynamicArtworkEnabled,
                    onArtworkIntervalMinutesChange = viewModel::setArtworkIntervalMinutes,
                    onScreenTimeEnabledChange = viewModel::setScreenTimeEnabled,
                    onShowScreenTimeOnLeftPageChange = viewModel::setShowScreenTimeOnLeftPage,
                    onMusicPlayerEnabledChange = viewModel::setMusicPlayerEnabled,
                    onMusicDynamicColorEnabledChange = viewModel::setMusicDynamicColorEnabled,
                    onOpenMediaAccessSettings = {
                        runCatching {
                            startActivity(viewModel.createNotificationListenerSettingsIntent())
                        }
                    },
                    onMusicPrevious = viewModel::onMusicPrevious,
                    onMusicPlayPause = viewModel::onMusicPlayPause,
                    onMusicNext = viewModel::onMusicNext,
                    onMusicSeekTo = viewModel::onMusicSeekTo,
                    onOpenSlotPicker = viewModel::openSlotPicker,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onAppSelectedInSheet = viewModel::onAppSelectedInSheet,
                    onLaunchApp = viewModel::launchApp,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onToggleHeroCardMode = viewModel::toggleHeroCardMode,
                    onSelectArtworkPreset = viewModel::setHeroArtworkPreset,
                    onCheckArtworkRotation = viewModel::checkArtworkRotationIfDue,
                    onToggleGreetingCardMode = viewModel::toggleGreetingCardMode,
                    onSaveGreetingName = viewModel::setGreetingName,
                    onRequestUsageAccess = {
                        runCatching { startActivity(viewModel.createUsageAccessSettingsIntent()) }
                    },
                    onOpenScreenTimeDashboard = viewModel::openDigitalWellbeingOrUsageAccess,
                    onOpenBatterySettings = {
                        runCatching {
                            startActivity(
                                Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        }
                    },
                    onRequestDefaultLauncher = {
                        defaultHomeLauncher.launch(
                            DefaultLauncherHelper.createSetDefaultHomeIntent(this),
                        )
                    },
                    onClearStatusMessage = viewModel::clearStatusMessage,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherResumed(DefaultLauncherHelper.isDefaultLauncher(this))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.closeAppSheet()
            viewModel.closeSettings()
            viewModel.resetToPrimaryHomePage()
        }
    }

    private fun applyWindowWallpaperBlur(blurDp: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val clampedDp = blurDp.coerceIn(0f, 30f)
        val effectiveBlurDp = clampedDp * 0.25f
        val radiusPx = if (effectiveBlurDp <= 0f) {
            0
        } else {
            (effectiveBlurDp * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        }
        if (radiusPx == lastAppliedWallpaperBlurPx) return
        lastAppliedWallpaperBlurPx = radiusPx

        val attrs = WindowManager.LayoutParams().apply { copyFrom(window.attributes) }
        if (radiusPx == 0) {
            attrs.flags = attrs.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            attrs.blurBehindRadius = 0
        } else {
            attrs.flags = attrs.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            attrs.blurBehindRadius = radiusPx
            attrs.dimAmount = 0f
        }
        window.attributes = attrs
    }
}
