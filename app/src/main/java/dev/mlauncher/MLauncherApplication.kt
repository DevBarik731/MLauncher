package dev.mlauncher

import android.app.Application
import dev.mlauncher.data.apps.InstalledAppsRepository
import dev.mlauncher.data.prefs.LauncherPreferencesRepository
import dev.mlauncher.data.system.DeviceStatusProvider
import dev.mlauncher.data.system.MusicPlaybackRepository
import dev.mlauncher.data.system.ScreenTimeRepository
import dev.mlauncher.data.system.WallpaperThemeProvider

class AppContainer(application: Application) {
    val installedAppsRepository: InstalledAppsRepository by lazy {
        InstalledAppsRepository(application)
    }
    val preferencesRepository: LauncherPreferencesRepository by lazy {
        LauncherPreferencesRepository(application)
    }
    val deviceStatusProvider: DeviceStatusProvider by lazy {
        DeviceStatusProvider(application)
    }
    val screenTimeRepository: ScreenTimeRepository by lazy {
        ScreenTimeRepository(application)
    }
    val musicPlaybackRepository: MusicPlaybackRepository by lazy {
        MusicPlaybackRepository(application)
    }
    val wallpaperThemeProvider: WallpaperThemeProvider by lazy {
        WallpaperThemeProvider(application)
    }
}

class MLauncherApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
