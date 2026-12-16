package dev.mlauncher.data.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Discovers installed launchable apps across user profiles and launches them via [LauncherApps].
 */
class InstalledAppsRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val launcherApps: LauncherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager: UserManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager

    /**
     * Streams the sorted list of launchable apps and refreshes automatically when packages
     * are installed, updated, or removed.
     */
    fun observeInstalledApps(): Flow<List<AppInfo>> = callbackFlow {
        fun emitCurrentApps() {
            launch(ioDispatcher) {
                trySend(loadInstalledApps())
            }
        }

        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = emitCurrentApps()
            override fun onPackageAdded(packageName: String, user: UserHandle) = emitCurrentApps()
            override fun onPackageChanged(packageName: String, user: UserHandle) = emitCurrentApps()
            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = emitCurrentApps()

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = emitCurrentApps()
        }

        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        emitCurrentApps()

        awaitClose {
            launcherApps.unregisterCallback(callback)
        }
    }.flowOn(ioDispatcher)

    /**
     * Queries all launchable activities across active user profiles, excluding this launcher itself.
     */
    fun loadInstalledApps(): List<AppInfo> {
        val ownPackage = context.packageName
        val profiles = userManager.userProfiles
        val discovered = mutableListOf<AppInfo>()

        for (profile in profiles) {
            val activities: List<LauncherActivityInfo> =
                launcherApps.getActivityList(null, profile)
            val profileSerial = userManager.getSerialNumberForUser(profile)

            for (activityInfo in activities) {
                val component = activityInfo.componentName
                if (component.packageName == ownPackage) continue

                val stableKey = buildStableKey(component, profileSerial)

                discovered.add(
                    AppInfo(
                        label = activityInfo.label?.toString()?.takeIf { it.isNotBlank() }
                            ?: component.packageName,
                        componentName = component,
                        userHandle = profile,
                        stableKey = stableKey,
                    ),
                )
            }
        }

        return discovered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    /**
     * Launches [app] using [LauncherApps.startMainActivity], falling back to a standard
     * [Intent.ACTION_MAIN] launch if needed.
     */
    fun launchApp(app: AppInfo, sourceBounds: Rect? = null): Result<Unit> {
        return runCatching {
            try {
                launcherApps.startMainActivity(
                    app.componentName,
                    app.userHandle,
                    sourceBounds,
                    null,
                )
            } catch (_: SecurityException) {
                launchViaFallbackIntent(app.componentName)
            } catch (_: ActivityNotFoundException) {
                launchViaFallbackIntent(app.componentName)
            }
        }
    }

    /**
     * Opens the Android system App Info screen for [app].
     */
    fun openAppInfo(app: AppInfo, sourceBounds: Rect? = null): Result<Unit> {
        return runCatching {
            launcherApps.startAppDetailsActivity(
                app.componentName,
                app.userHandle,
                sourceBounds,
                null,
            )
        }
    }

    private fun launchViaFallbackIntent(component: ComponentName) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            this.component = component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        context.startActivity(intent)
    }

    companion object {
        fun buildStableKey(component: ComponentName, profileSerial: Long): String {
            return "${component.flattenToShortString()}@$profileSerial"
        }
    }
}
