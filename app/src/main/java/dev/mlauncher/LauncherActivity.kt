package dev.mlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import dev.mlauncher.data.system.DefaultLauncherHelper
import dev.mlauncher.ui.LauncherViewModel
import dev.mlauncher.ui.home.HomeRoute
import dev.mlauncher.ui.theme.MLauncherTheme

class LauncherActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels {
        val container = (application as MLauncherApplication).container
        LauncherViewModel.Factory(
            appsRepository = container.installedAppsRepository,
            preferencesRepository = container.preferencesRepository,
            deviceStatusProvider = container.deviceStatusProvider,
            screenTimeRepository = container.screenTimeRepository,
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
            MLauncherTheme {
                HomeRoute(
                    homeUiStateFlow = viewModel.homeUiState,
                    heroCardUiStateFlow = viewModel.heroCardUiState,
                    screenTimeStateFlow = viewModel.screenTimeState,
                    drawerUiStateFlow = viewModel.drawerUiState,
                    searchQueryFlow = viewModel.searchQuery,
                    onOpenAppSheet = viewModel::openAppSheet,
                    onCloseAppSheet = viewModel::closeAppSheet,
                    onDrawerCloseSettled = viewModel::onDrawerCloseSettled,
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
        }
    }
}
