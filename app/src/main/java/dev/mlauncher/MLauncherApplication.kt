package dev.mlauncher

import android.app.Application
import dev.mlauncher.data.apps.InstalledAppsRepository
import dev.mlauncher.data.prefs.LauncherPreferencesRepository
import dev.mlauncher.data.system.DeviceStatusProvider
import dev.mlauncher.data.system.ScreenTimeRepository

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
}

class MLauncherApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
