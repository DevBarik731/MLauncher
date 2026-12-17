package dev.mlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mlauncher.R
import dev.mlauncher.data.apps.AppInfo
import dev.mlauncher.data.prefs.HeroArtworkPreset
import dev.mlauncher.data.prefs.HeroArtworkRotator
import dev.mlauncher.data.prefs.HomeSlotGroup
import dev.mlauncher.data.prefs.HomeWidgetId
import dev.mlauncher.data.prefs.LauncherThemeMode
import dev.mlauncher.data.system.BatteryStatus
import dev.mlauncher.data.system.LeftPageScreenTimeState
import dev.mlauncher.data.system.MusicPlaybackState
import dev.mlauncher.data.system.ScreenTimeState
import dev.mlauncher.ui.DrawerUiState
import dev.mlauncher.ui.HeroCardUiState
import dev.mlauncher.ui.HomeUiState
import dev.mlauncher.ui.ThemeUiState
import dev.mlauncher.ui.home.components.BatteryCapsuleWidget
import dev.mlauncher.ui.home.components.DrawerMotionController
import dev.mlauncher.ui.home.components.DrawerSettleMath
import dev.mlauncher.ui.home.components.HeroArtworkCard
import dev.mlauncher.ui.home.components.InWindowAppDrawer
import dev.mlauncher.ui.home.components.LeftScreenTimePage
import dev.mlauncher.ui.home.components.PetalQuickGrid
import dev.mlauncher.ui.home.components.RightMusicPlayerPage
import dev.mlauncher.ui.home.components.ScreenTimeCard
import dev.mlauncher.ui.home.components.SettingsScreen
import dev.mlauncher.ui.home.components.detectHomeDrawerOpenGesture
import dev.mlauncher.ui.theme.LocalMLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

private enum class HomePageSlot {
    LEFT_SCREEN_TIME,
    PRIMARY_HOME,
    RIGHT_MUSIC_PLAYER,
}

@Composable
fun HomeRoute(
    homeUiStateFlow: StateFlow<HomeUiState>,
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    screenTimeStateFlow: StateFlow<ScreenTimeState>,
    leftPageScreenTimeStateFlow: StateFlow<LeftPageScreenTimeState>,
    musicPlaybackStateFlow: StateFlow<MusicPlaybackState>,
    drawerUiStateFlow: StateFlow<DrawerUiState>,
    themeUiStateFlow: StateFlow<ThemeUiState>,
    isSettingsOpenFlow: StateFlow<Boolean>,
    hasLeftPageFlow: StateFlow<Boolean>,
    screenTimeEnabledFlow: StateFlow<Boolean>,
    showScreenTimeOnLeftPageFlow: StateFlow<Boolean>,
    musicPlayerEnabledFlow: StateFlow<Boolean>,
    musicDynamicColorEnabledFlow: StateFlow<Boolean>,
    hasMediaAccessFlow: StateFlow<Boolean>,
    homePageResetSignalFlow: StateFlow<Int>,
    wallpaperBlurDpFlow: StateFlow<Float>,
    searchQueryFlow: StateFlow<String>,
    onOpenAppSheet: () -> Unit,
    onCloseAppSheet: () -> Unit,
    onDrawerCloseSettled: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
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
    onMusicPrevious: () -> Unit,
    onMusicPlayPause: () -> Unit,
    onMusicNext: () -> Unit,
    onMusicSeekTo: (Long) -> Unit,
    onOpenSlotPicker: (HomeSlotGroup, Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAppSelectedInSheet: (AppInfo) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onToggleHeroCardMode: () -> Unit,
    onSelectArtworkPreset: (HeroArtworkPreset) -> Unit,
    onCheckArtworkRotation: () -> Unit,
    onToggleGreetingCardMode: () -> Unit,
    onSaveGreetingName: (String) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onOpenScreenTimeDashboard: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val drawerController = remember(scope) { DrawerMotionController(scope) }

    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var isSeekingMusicProgress by remember { mutableStateOf(false) }

    val hasLeftPage by hasLeftPageFlow.collectAsStateWithLifecycle()
    val hasRightPage by musicPlayerEnabledFlow.collectAsStateWithLifecycle()
    val isSettingsOpen by isSettingsOpenFlow.collectAsStateWithLifecycle()
    val homePageResetSignal by homePageResetSignalFlow.collectAsStateWithLifecycle()

    val pages = remember(hasLeftPage, hasRightPage) {
        buildList(3) {
            if (hasLeftPage) add(HomePageSlot.LEFT_SCREEN_TIME)
            add(HomePageSlot.PRIMARY_HOME)
            if (hasRightPage) add(HomePageSlot.RIGHT_MUSIC_PLAYER)
        }
    }
    val primaryPageIndex = remember(pages) {
        pages.indexOf(HomePageSlot.PRIMARY_HOME).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = primaryPageIndex,
        pageCount = { pages.size },
    )

    LaunchedEffect(pages) {
        if (pagerState.currentPage != primaryPageIndex) {
            pagerState.scrollToPage(primaryPageIndex)
        }
    }

    LaunchedEffect(homePageResetSignal) {
        if (homePageResetSignal > 0 && pagerState.currentPage != primaryPageIndex) {
            pagerState.animateScrollToPage(primaryPageIndex)
        }
    }

    val navInsets = WindowInsets.navigationBars
    val gestureInsets = WindowInsets.systemGestures
    val imeInsets = WindowInsets.ime
    val minBottomMarginPx = with(density) { 36.dp.toPx() }

    val homeDragModifier = Modifier.pointerInput(drawerController) {
        detectHomeDrawerOpenGesture(
            containerHeightPx = { containerHeightPx },
            bottomExclusionPx = {
                maxOf(
                    navInsets.getBottom(density).toFloat(),
                    gestureInsets.getBottom(density).toFloat(),
                    minBottomMarginPx,
                )
            },
            controller = drawerController,
            onDrawerOpened = onOpenAppSheet,
            onDrawerClosed = onCloseAppSheet,
            isGestureBlocked = { isSeekingMusicProgress },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                val height = size.height.toFloat()
                if (height > 0f && (containerHeightPx == 0f || imeInsets.getBottom(density) == 0)) {
                    containerHeightPx = height
                    sheetHeightPx = height
                    drawerController.updateClosedOffset(
                        newClosedOffsetPx = height,
                        isOpenInModel = drawerUiStateFlow.value.isOpen,
                    )
                }
            },
    ) {
        HomePagerContainer(
            pagerState = pagerState,
            pages = pages,
            userScrollEnabled = pages.size > 1 &&
                !drawerController.isDrawerActive &&
                !isSettingsOpen &&
                !isSeekingMusicProgress,
            isOverlayActive = drawerController.isDrawerActive || isSettingsOpen,
            homeDragModifier = homeDragModifier,
            homeUiStateFlow = homeUiStateFlow,
            heroCardUiStateFlow = heroCardUiStateFlow,
            screenTimeStateFlow = screenTimeStateFlow,
            leftPageScreenTimeStateFlow = leftPageScreenTimeStateFlow,
            musicPlaybackStateFlow = musicPlaybackStateFlow,
            musicDynamicColorEnabledFlow = musicDynamicColorEnabledFlow,
            isDrawerActiveProvider = { drawerController.isDrawerActive || drawerUiStateFlow.value.isOpen },
            isSettingsOpenProvider = { isSettingsOpenFlow.value },
            onOpenSettings = onOpenSettings,
            onOpenSlotPicker = onOpenSlotPicker,
            onLaunchApp = onLaunchApp,
            onToggleHeroCardMode = onToggleHeroCardMode,
            onSelectArtworkPreset = onSelectArtworkPreset,
            onCheckArtworkRotation = onCheckArtworkRotation,
            onToggleGreetingCardMode = onToggleGreetingCardMode,
            onSaveGreetingName = onSaveGreetingName,
            onRequestUsageAccess = onRequestUsageAccess,
            onOpenScreenTimeDashboard = onOpenScreenTimeDashboard,
            onOpenMediaAccessSettings = onOpenMediaAccessSettings,
            onMusicPrevious = onMusicPrevious,
            onMusicPlayPause = onMusicPlayPause,
            onMusicNext = onMusicNext,
            onMusicSeekTo = onMusicSeekTo,
            onMusicSeekingChange = { isSeekingMusicProgress = it },
            onOpenBatterySettings = onOpenBatterySettings,
            onRequestDefaultLauncher = onRequestDefaultLauncher,
            onClearStatusMessage = onClearStatusMessage,
        )

        DrawerSheetHost(
            drawerUiStateFlow = drawerUiStateFlow,
            searchQueryFlow = searchQueryFlow,
            controller = drawerController,
            sheetHeightPx = sheetHeightPx,
            imeInsets = imeInsets,
            onOpenAppSheet = onOpenAppSheet,
            onCloseAppSheet = onCloseAppSheet,
            onDrawerCloseSettled = onDrawerCloseSettled,
            onSearchQueryChange = onSearchQueryChange,
            onAppSelectedInSheet = onAppSelectedInSheet,
            onOpenAppInfo = onOpenAppInfo,
            onBackWhenDrawerClosed = {
                if (pagerState.currentPage != primaryPageIndex) {
                    scope.launch {
                        pagerState.animateScrollToPage(primaryPageIndex)
                    }
                }
            },
        )

        SettingsHost(
            homeUiStateFlow = homeUiStateFlow,
            heroCardUiStateFlow = heroCardUiStateFlow,
            themeUiStateFlow = themeUiStateFlow,
            wallpaperBlurDpFlow = wallpaperBlurDpFlow,
            screenTimeEnabledFlow = screenTimeEnabledFlow,
            showScreenTimeOnLeftPageFlow = showScreenTimeOnLeftPageFlow,
            musicPlayerEnabledFlow = musicPlayerEnabledFlow,
            musicDynamicColorEnabledFlow = musicDynamicColorEnabledFlow,
            hasMediaAccessFlow = hasMediaAccessFlow,
            isSettingsOpenFlow = isSettingsOpenFlow,
            onSelectTheme = onSelectTheme,
            onSetWidgetVisibility = onSetWidgetVisibility,
            onWallpaperBlurChange = onWallpaperBlurChange,
            onArtworkBlurChange = onArtworkBlurChange,
            onDynamicArtworkEnabledChange = onDynamicArtworkEnabledChange,
            onArtworkIntervalMinutesChange = onArtworkIntervalMinutesChange,
            onScreenTimeEnabledChange = onScreenTimeEnabledChange,
            onShowScreenTimeOnLeftPageChange = onShowScreenTimeOnLeftPageChange,
            onMusicPlayerEnabledChange = onMusicPlayerEnabledChange,
            onMusicDynamicColorEnabledChange = onMusicDynamicColorEnabledChange,
            onOpenMediaAccessSettings = onOpenMediaAccessSettings,
            onClose = onCloseSettings,
        )
    }
}

@Composable
private fun HomePagerContainer(
    pagerState: PagerState,
    pages: List<HomePageSlot>,
    userScrollEnabled: Boolean,
    isOverlayActive: Boolean,
    homeDragModifier: Modifier,
    homeUiStateFlow: StateFlow<HomeUiState>,
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    screenTimeStateFlow: StateFlow<ScreenTimeState>,
    leftPageScreenTimeStateFlow: StateFlow<LeftPageScreenTimeState>,
    musicPlaybackStateFlow: StateFlow<MusicPlaybackState>,
    musicDynamicColorEnabledFlow: StateFlow<Boolean>,
    isDrawerActiveProvider: () -> Boolean,
    isSettingsOpenProvider: () -> Boolean,
    onOpenSettings: () -> Unit,
    onOpenSlotPicker: (HomeSlotGroup, Int) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onToggleHeroCardMode: () -> Unit,
    onSelectArtworkPreset: (HeroArtworkPreset) -> Unit,
    onCheckArtworkRotation: () -> Unit,
    onToggleGreetingCardMode: () -> Unit,
    onSaveGreetingName: (String) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onOpenScreenTimeDashboard: () -> Unit,
    onOpenMediaAccessSettings: () -> Unit,
    onMusicPrevious: () -> Unit,
    onMusicPlayPause: () -> Unit,
    onMusicNext: () -> Unit,
    onMusicSeekTo: (Long) -> Unit,
    onMusicSeekingChange: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(homeDragModifier),
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = userScrollEnabled,
            beyondViewportPageCount = 0,
            key = { page -> pages[page].name },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (pages[page]) {
                HomePageSlot.LEFT_SCREEN_TIME -> {
                    LeftScreenTimePageHost(
                        leftPageStateFlow = leftPageScreenTimeStateFlow,
                        onRequestPermission = onRequestUsageAccess,
                    )
                }
                HomePageSlot.PRIMARY_HOME -> {
                    HomeSurface(
                        homeUiStateFlow = homeUiStateFlow,
                        heroCardUiStateFlow = heroCardUiStateFlow,
                        screenTimeStateFlow = screenTimeStateFlow,
                        isDrawerActiveProvider = isDrawerActiveProvider,
                        isSettingsOpenProvider = isSettingsOpenProvider,
                        onOpenSettings = onOpenSettings,
                        onOpenSlotPicker = onOpenSlotPicker,
                        onLaunchApp = onLaunchApp,
                        onToggleHeroCardMode = onToggleHeroCardMode,
                        onSelectArtworkPreset = onSelectArtworkPreset,
                        onCheckArtworkRotation = onCheckArtworkRotation,
                        onToggleGreetingCardMode = onToggleGreetingCardMode,
                        onSaveGreetingName = onSaveGreetingName,
                        onRequestUsageAccess = onRequestUsageAccess,
                        onOpenScreenTimeDashboard = onOpenScreenTimeDashboard,
                        onOpenBatterySettings = onOpenBatterySettings,
                        onRequestDefaultLauncher = onRequestDefaultLauncher,
                        onClearStatusMessage = onClearStatusMessage,
                    )
                }
                HomePageSlot.RIGHT_MUSIC_PLAYER -> {
                    val isPageVisible = !isOverlayActive && (
                        pagerState.currentPage == page ||
                            (pagerState.isScrollInProgress && pagerState.targetPage == page)
                        )
                    RightMusicPlayerPageHost(
                        musicPlaybackStateFlow = musicPlaybackStateFlow,
                        musicDynamicColorEnabledFlow = musicDynamicColorEnabledFlow,
                        isPageVisible = isPageVisible,
                        onPrevious = onMusicPrevious,
                        onPlayPause = onMusicPlayPause,
                        onNext = onMusicNext,
                        onSeekTo = onMusicSeekTo,
                        onSeekingChange = onMusicSeekingChange,
                        onRequestPermission = onOpenMediaAccessSettings,
                    )
                }
            }
        }

        if (pages.size > 1) {
            HomePageIndicator(
                pageCount = pages.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun HomePageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until pageCount) {
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 16.dp else 5.dp,
                animationSpec = tween(durationMillis = 180),
                label = "page_indicator_width",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            palette.textPrimary.copy(alpha = 0.84f)
                        } else {
                            palette.textPrimary.copy(alpha = 0.30f)
                        },
                    ),
            )
        }
    }
}

@Composable
private fun LeftScreenTimePageHost(
    leftPageStateFlow: StateFlow<LeftPageScreenTimeState>,
    onRequestPermission: () -> Unit,
) {
    val state by leftPageStateFlow.collectAsStateWithLifecycle()

    LeftScreenTimePage(
        state = state,
        onRequestPermission = onRequestPermission,
    )
}

@Composable
private fun RightMusicPlayerPageHost(
    musicPlaybackStateFlow: StateFlow<MusicPlaybackState>,
    musicDynamicColorEnabledFlow: StateFlow<Boolean>,
    isPageVisible: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekingChange: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
) {
    val state by musicPlaybackStateFlow.collectAsStateWithLifecycle()
    val dynamicColorEnabled by musicDynamicColorEnabledFlow.collectAsStateWithLifecycle()

    RightMusicPlayerPage(
        state = state,
        isPageVisible = isPageVisible,
        dynamicColorEnabled = dynamicColorEnabled,
        onPrevious = onPrevious,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onSeekTo = onSeekTo,
        onSeekingChange = onSeekingChange,
        onRequestPermission = onRequestPermission,
    )
}

@Composable
private fun HomeSurface(
    homeUiStateFlow: StateFlow<HomeUiState>,
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    screenTimeStateFlow: StateFlow<ScreenTimeState>,
    isDrawerActiveProvider: () -> Boolean,
    isSettingsOpenProvider: () -> Boolean,
    onOpenSettings: () -> Unit,
    onOpenSlotPicker: (HomeSlotGroup, Int) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onToggleHeroCardMode: () -> Unit,
    onSelectArtworkPreset: (HeroArtworkPreset) -> Unit,
    onCheckArtworkRotation: () -> Unit,
    onToggleGreetingCardMode: () -> Unit,
    onSaveGreetingName: (String) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onOpenScreenTimeDashboard: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val uiState by homeUiStateFlow.collectAsStateWithLifecycle()
    val palette = LocalMLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showEditNameDialog by remember { mutableStateOf(false) }

    val hiddenWidgets = uiState.hiddenWidgets

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearStatusMessage()
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            if (!isDrawerActiveProvider() && !isSettingsOpenProvider()) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenSettings()
                            }
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!uiState.isDefaultLauncher) {
                    Box(modifier = Modifier.blockEmptyAreaLongPress()) {
                        SetDefaultHomeBanner(onClick = onRequestDefaultLauncher)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.weight(0.10f))

                    val heroSlotModifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.50f)
                        .heightIn(min = 190.dp, max = 248.dp)
                    if (HomeWidgetId.HERO_ARTWORK !in hiddenWidgets) {
                        Box(modifier = heroSlotModifier.blockEmptyAreaLongPress()) {
                            HeroArtworkCardHost(
                                heroCardUiStateFlow = heroCardUiStateFlow,
                                onToggleMode = onToggleHeroCardMode,
                                onSelectArtworkPreset = onSelectArtworkPreset,
                                onCheckArtworkRotation = onCheckArtworkRotation,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        Spacer(modifier = heroSlotModifier)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.74f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (uiState.screenTimeEnabled && HomeWidgetId.SCREEN_TIME !in hiddenWidgets) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.48f)
                                    .blockEmptyAreaLongPress(),
                            ) {
                                ScreenTimeCardHost(
                                    screenTimeStateFlow = screenTimeStateFlow,
                                    onRequestUsageAccess = onRequestUsageAccess,
                                    onOpenScreenTimeDashboard = onOpenScreenTimeDashboard,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Asymmetric 2-column bento grid at natural compact height
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.43f)
                                .fillMaxHeight(),
                        ) {
                            if (HomeWidgetId.TEXT_SHORTCUTS !in hiddenWidgets) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .blockEmptyAreaLongPress(),
                                ) {
                                    TextShortcutColumnCard(
                                        apps = uiState.textListApps,
                                        onLaunchApp = onLaunchApp,
                                        onReassignSlot = { index ->
                                            onOpenSlotPicker(HomeSlotGroup.TEXT_LIST, index)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.57f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.35f),
                            ) {
                                if (HomeWidgetId.GREETING_CARD !in hiddenWidgets) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .blockEmptyAreaLongPress(),
                                    ) {
                                        GreetingInfoCard(
                                            greetingName = uiState.greetingName,
                                            showStats = uiState.showBatteryStatsCard,
                                            batteryStatus = uiState.batteryStatus,
                                            installedCount = uiState.totalAppCount,
                                            onToggleMode = onToggleGreetingCardMode,
                                            onEditName = { showEditNameDialog = true },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.65f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .fillMaxHeight(),
                                ) {
                                    if (HomeWidgetId.BATTERY_CAPSULE !in hiddenWidgets) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .blockEmptyAreaLongPress(),
                                        ) {
                                            BatteryCapsuleWidget(
                                                batteryStatus = uiState.batteryStatus,
                                                onClick = onOpenBatterySettings,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                ) {
                                    if (HomeWidgetId.PETAL_GRID !in hiddenWidgets) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .blockEmptyAreaLongPress(),
                                        ) {
                                            PetalQuickGrid(
                                                apps = uiState.petalApps,
                                                onLaunchApp = onLaunchApp,
                                                onReassignSlot = { index ->
                                                    onOpenSlotPicker(HomeSlotGroup.PETAL_GRID, index)
                                                },
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(0.16f))
                }
            }
        }
    }

    if (showEditNameDialog) {
        EditGreetingNameDialog(
            initialName = uiState.greetingName,
            onDismiss = { showEditNameDialog = false },
            onSave = { updated ->
                onSaveGreetingName(updated)
                showEditNameDialog = false
            },
        )
    }
}

@Composable
private fun HeroArtworkCardHost(
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    onToggleMode: () -> Unit,
    onSelectArtworkPreset: (HeroArtworkPreset) -> Unit,
    onCheckArtworkRotation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val heroState by heroCardUiStateFlow.collectAsStateWithLifecycle()

    // Schedule a single suspend until the next rotation boundary when dynamic artwork is enabled;
    // runs in both Date and Clock views and reschedules cleanly when interval or state changes.
    LaunchedEffect(
        heroState.dynamicArtworkEnabled,
        heroState.artworkIntervalMinutes,
        heroState.lastRotatedAtMillis,
    ) {
        if (!heroState.dynamicArtworkEnabled) return@LaunchedEffect
        val lastRotated = heroState.lastRotatedAtMillis
        if (lastRotated > 0L) {
            val intervalMs = HeroArtworkRotator.intervalMillis(heroState.artworkIntervalMinutes)
            val remainingMs = (intervalMs - (System.currentTimeMillis() - lastRotated))
                .coerceAtLeast(1_000L)
            delay(remainingMs)
            onCheckArtworkRotation()
        }
    }

    HeroArtworkCard(
        artworkPreset = heroState.artworkPreset,
        showClockView = heroState.showClockView,
        artworkBlurDp = heroState.artworkBlurDp,
        onToggleMode = onToggleMode,
        onSelectArtworkPreset = onSelectArtworkPreset,
        modifier = modifier,
    )
}

@Composable
private fun ScreenTimeCardHost(
    screenTimeStateFlow: StateFlow<ScreenTimeState>,
    onRequestUsageAccess: () -> Unit,
    onOpenScreenTimeDashboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenTimeState by screenTimeStateFlow.collectAsStateWithLifecycle()

    ScreenTimeCard(
        state = screenTimeState,
        onRequestPermission = onRequestUsageAccess,
        onOpenDashboard = onOpenScreenTimeDashboard,
        modifier = modifier,
    )
}

@Composable
private fun DrawerSheetHost(
    drawerUiStateFlow: StateFlow<DrawerUiState>,
    searchQueryFlow: StateFlow<String>,
    controller: DrawerMotionController,
    sheetHeightPx: Float,
    imeInsets: WindowInsets,
    onOpenAppSheet: () -> Unit,
    onCloseAppSheet: () -> Unit,
    onDrawerCloseSettled: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAppSelectedInSheet: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onBackWhenDrawerClosed: () -> Unit = {},
) {
    val drawerState by drawerUiStateFlow.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen && !controller.targetOpen && !controller.isDragging) {
            controller.animateToOpen()
        } else if (!drawerState.isOpen && controller.targetOpen && !controller.isDragging) {
            keyboardController?.hide()
            focusManager.clearFocus()
            controller.animateToClosed {
                onDrawerCloseSettled()
            }
        }
    }

    // Back dismisses keyboard first if visible, otherwise closes the drawer regardless of query,
    // and keeps the user on Home when the drawer is already closed.
    BackHandler(enabled = true) {
        when (
            DrawerSettleMath.decideBackAction(
                isKeyboardVisible = imeInsets.getBottom(density) > 0,
                isDrawerOpenOrActive = controller.isDrawerActive || drawerState.isOpen,
            )
        ) {
            DrawerSettleMath.BackAction.DISMISS_KEYBOARD -> {
                keyboardController?.hide()
                focusManager.clearFocus()
            }
            DrawerSettleMath.BackAction.CLOSE_DRAWER -> {
                controller.animateToClosed {
                    onCloseAppSheet()
                }
            }
            DrawerSettleMath.BackAction.NONE -> onBackWhenDrawerClosed()
        }
    }

    InWindowAppDrawer(
        drawerState = drawerState,
        searchQueryFlow = searchQueryFlow,
        controller = controller,
        sheetHeightPx = sheetHeightPx,
        onSearchQueryChange = onSearchQueryChange,
        onSelectApp = onAppSelectedInSheet,
        onOpenAppInfo = onOpenAppInfo,
        onDrawerOpened = onOpenAppSheet,
        onRequestClose = {
            controller.animateToClosed {
                onCloseAppSheet()
            }
        },
    )
}

/**
 * Consumes the initial down event on [PointerEventPass.Main] after child widgets have already
 * processed it so parent empty-area long-press detection ignores touches inside widgets without
 * interfering with child clicks, child long-presses, or parent Initial-pass swipe gestures.
 */
private fun Modifier.blockEmptyAreaLongPress(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
        down.consume()
    }
}

@Composable
private fun SettingsHost(
    homeUiStateFlow: StateFlow<HomeUiState>,
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    themeUiStateFlow: StateFlow<ThemeUiState>,
    wallpaperBlurDpFlow: StateFlow<Float>,
    screenTimeEnabledFlow: StateFlow<Boolean>,
    showScreenTimeOnLeftPageFlow: StateFlow<Boolean>,
    musicPlayerEnabledFlow: StateFlow<Boolean>,
    musicDynamicColorEnabledFlow: StateFlow<Boolean>,
    hasMediaAccessFlow: StateFlow<Boolean>,
    isSettingsOpenFlow: StateFlow<Boolean>,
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
) {
    val isSettingsOpen by isSettingsOpenFlow.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = isSettingsOpen,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 18 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 18 },
    ) {
        val homeState by homeUiStateFlow.collectAsStateWithLifecycle()
        val heroState by heroCardUiStateFlow.collectAsStateWithLifecycle()
        val themeState by themeUiStateFlow.collectAsStateWithLifecycle()
        val wallpaperBlurDp by wallpaperBlurDpFlow.collectAsStateWithLifecycle()
        val screenTimeEnabled by screenTimeEnabledFlow.collectAsStateWithLifecycle()
        val showScreenTimeOnLeftPage by showScreenTimeOnLeftPageFlow.collectAsStateWithLifecycle()
        val musicPlayerEnabled by musicPlayerEnabledFlow.collectAsStateWithLifecycle()
        val musicDynamicColorEnabled by musicDynamicColorEnabledFlow.collectAsStateWithLifecycle()
        val hasMediaAccess by hasMediaAccessFlow.collectAsStateWithLifecycle()

        SettingsScreen(
            selectedTheme = themeState.themeMode,
            wallpaperSeed = themeState.wallpaperSeed,
            hiddenWidgets = homeState.hiddenWidgets,
            wallpaperBlurDp = wallpaperBlurDp,
            artworkBlurDp = heroState.artworkBlurDp,
            dynamicArtworkEnabled = heroState.dynamicArtworkEnabled,
            artworkIntervalMinutes = heroState.artworkIntervalMinutes,
            screenTimeEnabled = screenTimeEnabled,
            showScreenTimeOnLeftPage = showScreenTimeOnLeftPage,
            musicPlayerEnabled = musicPlayerEnabled,
            musicDynamicColorEnabled = musicDynamicColorEnabled,
            hasMediaAccess = hasMediaAccess,
            onSelectTheme = onSelectTheme,
            onSetWidgetVisibility = onSetWidgetVisibility,
            onWallpaperBlurChange = onWallpaperBlurChange,
            onArtworkBlurChange = onArtworkBlurChange,
            onDynamicArtworkEnabledChange = onDynamicArtworkEnabledChange,
            onArtworkIntervalMinutesChange = onArtworkIntervalMinutesChange,
            onScreenTimeEnabledChange = onScreenTimeEnabledChange,
            onShowScreenTimeOnLeftPageChange = onShowScreenTimeOnLeftPageChange,
            onMusicPlayerEnabledChange = onMusicPlayerEnabledChange,
            onMusicDynamicColorEnabledChange = onMusicDynamicColorEnabledChange,
            onOpenMediaAccessSettings = onOpenMediaAccessSettings,
            onClose = onClose,
        )
    }
}

@Composable
private fun SetDefaultHomeBanner(onClick: () -> Unit) {
    val palette = LocalMLauncherPalette.current

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Home,
                contentDescription = null,
                tint = palette.accentPrimary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.set_default_home),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TextShortcutColumnCard(
    apps: List<AppInfo>,
    onLaunchApp: (AppInfo) -> Unit,
    onReassignSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.surfaceCard,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (index in 0 until 5) {
                val app = apps.getOrNull(index)
                val accent = palette.textSlotAccents[index % palette.textSlotAccents.size]
                val label = app?.label?.lowercase(Locale.getDefault()) ?: "assign +"

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (app != null) onLaunchApp(app) else onReassignSlot(index)
                            },
                            onLongClick = { onReassignSlot(index) },
                        )
                        .padding(vertical = 4.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (app != null) accent else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GreetingInfoCard(
    greetingName: String,
    showStats: Boolean,
    batteryStatus: BatteryStatus,
    installedCount: Int,
    onToggleMode: () -> Unit,
    onEditName: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val displayText = if (showStats) {
        val chargeSuffix = if (batteryStatus.isCharging) " · charging" else ""
        "battery ${batteryStatus.levelPercent}%$chargeSuffix.\n$installedCount apps installed."
    } else {
        "hello, ${greetingName.lowercase(Locale.getDefault())}."
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surfaceCard)
            .combinedClickable(
                onClick = onToggleMode,
                onLongClick = onEditName,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = displayText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
            color = palette.textPrimary.copy(alpha = 0.88f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EditGreetingNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.edit_greeting_name)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }) {
                Text(text = stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}
