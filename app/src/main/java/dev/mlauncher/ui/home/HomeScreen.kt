package dev.mlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import dev.mlauncher.data.system.BatteryStatus
import dev.mlauncher.data.system.ScreenTimeState
import dev.mlauncher.ui.DrawerUiState
import dev.mlauncher.ui.HeroCardUiState
import dev.mlauncher.ui.HomeUiState
import dev.mlauncher.ui.home.components.BatteryCapsuleWidget
import dev.mlauncher.ui.home.components.DrawerMotionController
import dev.mlauncher.ui.home.components.DrawerSettleMath
import dev.mlauncher.ui.home.components.HeroArtworkCard
import dev.mlauncher.ui.home.components.InWindowAppDrawer
import dev.mlauncher.ui.home.components.PetalQuickGrid
import dev.mlauncher.ui.home.components.ScreenTimeCard
import dev.mlauncher.ui.home.components.detectHomeDrawerOpenGesture
import dev.mlauncher.ui.theme.MLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun HomeRoute(
    homeUiStateFlow: StateFlow<HomeUiState>,
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    screenTimeStateFlow: StateFlow<ScreenTimeState>,
    drawerUiStateFlow: StateFlow<DrawerUiState>,
    searchQueryFlow: StateFlow<String>,
    onOpenAppSheet: () -> Unit,
    onCloseAppSheet: () -> Unit,
    onDrawerCloseSettled: () -> Unit,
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
        HomeSurface(
            homeUiStateFlow = homeUiStateFlow,
            heroCardUiStateFlow = heroCardUiStateFlow,
            screenTimeStateFlow = screenTimeStateFlow,
            homeDragModifier = homeDragModifier,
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
        )
    }
}

@Composable
private fun HomeSurface(
    homeUiStateFlow: StateFlow<HomeUiState>,
    heroCardUiStateFlow: StateFlow<HeroCardUiState>,
    screenTimeStateFlow: StateFlow<ScreenTimeState>,
    homeDragModifier: Modifier,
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
    val snackbarHostState = remember { SnackbarHostState() }
    var showEditNameDialog by remember { mutableStateOf(false) }

    val scrimAlpha = if (uiState.showWallpaperScrim) {
        uiState.scrimOpacity
    } else {
        0f
    }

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
                .background(MLauncherPalette.AmoledBlack.copy(alpha = scrimAlpha))
                .padding(innerPadding)
                .then(homeDragModifier),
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
                    SetDefaultHomeBanner(onClick = onRequestDefaultLauncher)
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.weight(0.10f))

                    HeroArtworkCardHost(
                        heroCardUiStateFlow = heroCardUiStateFlow,
                        onToggleMode = onToggleHeroCardMode,
                        onSelectArtworkPreset = onSelectArtworkPreset,
                        onCheckArtworkRotation = onCheckArtworkRotation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.50f)
                            .heightIn(min = 190.dp, max = 248.dp),
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.74f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        ScreenTimeCardHost(
                            screenTimeStateFlow = screenTimeStateFlow,
                            onRequestUsageAccess = onRequestUsageAccess,
                            onOpenScreenTimeDashboard = onOpenScreenTimeDashboard,
                            modifier = Modifier.fillMaxWidth(0.48f),
                        )
                    }

                    // Asymmetric 2-column bento grid at natural compact height
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TextShortcutColumnCard(
                            apps = uiState.textListApps,
                            onLaunchApp = onLaunchApp,
                            onReassignSlot = { index ->
                                onOpenSlotPicker(HomeSlotGroup.TEXT_LIST, index)
                            },
                            modifier = Modifier
                                .weight(0.43f)
                                .fillMaxHeight(),
                        )

                        Column(
                            modifier = Modifier
                                .weight(0.57f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GreetingInfoCard(
                                greetingName = uiState.greetingName,
                                showStats = uiState.showBatteryStatsCard,
                                batteryStatus = uiState.batteryStatus,
                                installedCount = uiState.totalAppCount,
                                onToggleMode = onToggleGreetingCardMode,
                                onEditName = { showEditNameDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.35f),
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.65f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                BatteryCapsuleWidget(
                                    batteryStatus = uiState.batteryStatus,
                                    onClick = onOpenBatterySettings,
                                    modifier = Modifier
                                        .width(44.dp)
                                        .fillMaxHeight(),
                                )

                                PetalQuickGrid(
                                    apps = uiState.petalApps,
                                    onLaunchApp = onLaunchApp,
                                    onReassignSlot = { index ->
                                        onOpenSlotPicker(HomeSlotGroup.PETAL_GRID, index)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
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

    // Schedule a single suspend until the next hourly rotation boundary; runs in both Date and Clock views.
    LaunchedEffect(heroState.lastRotatedAtMillis) {
        val lastRotated = heroState.lastRotatedAtMillis
        if (lastRotated > 0L) {
            val remainingMs = (
                HeroArtworkRotator.ROTATION_INTERVAL_MS -
                    (System.currentTimeMillis() - lastRotated)
                ).coerceAtLeast(1_000L)
            delay(remainingMs)
            onCheckArtworkRotation()
        }
    }

    HeroArtworkCard(
        artworkPreset = heroState.artworkPreset,
        showClockView = heroState.showClockView,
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
            DrawerSettleMath.BackAction.NONE -> Unit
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

@Composable
private fun SetDefaultHomeBanner(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MLauncherPalette.SurfaceCard,
        border = BorderStroke(1.dp, MLauncherPalette.PastelLavender.copy(alpha = 0.4f)),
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
                tint = MLauncherPalette.PastelLavender,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.set_default_home),
                style = MaterialTheme.typography.labelMedium,
                color = MLauncherPalette.TextPrimary,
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
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MLauncherPalette.SurfaceCard,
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
                val accent = MLauncherPalette.TextSlotAccents[index % MLauncherPalette.TextSlotAccents.size]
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
                        color = if (app != null) accent else MLauncherPalette.TextSecondary,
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
    val displayText = if (showStats) {
        val chargeSuffix = if (batteryStatus.isCharging) " · charging" else ""
        "battery ${batteryStatus.levelPercent}%$chargeSuffix.\n$installedCount apps installed."
    } else {
        "hello, ${greetingName.lowercase(Locale.getDefault())}."
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MLauncherPalette.SurfaceCard)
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
            color = MLauncherPalette.TextPrimary.copy(alpha = 0.88f),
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
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MLauncherPalette.SurfaceCard,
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
