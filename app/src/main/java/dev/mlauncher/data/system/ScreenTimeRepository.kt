package dev.mlauncher.data.system

import android.Manifest
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.HashMap

@Immutable
data class ScreenTimeState(
    val hasPermission: Boolean = false,
    val totalMinutes: Long = 0L,
)

/**
 * Pure formatting helpers for local daily screen time.
 */
object ScreenTimeFormatter {
    fun formatMinutes(totalMinutes: Long): String {
        val clamped = totalMinutes.coerceAtLeast(0L)
        val hours = clamped / 60L
        val minutes = clamped % 60L
        return if (hours > 0L) {
            "${hours}h ${minutes}m"
        } else {
            "${minutes}m"
        }
    }
}

/**
 * Reads today's total screen time strictly locally via Android's [UsageStatsManager] and resolves
 * the system Digital Wellbeing / Screen Time dashboard with fallback to Usage Access settings.
 */
class ScreenTimeRepository(private val context: Context) {

    private val excludedPackages = setOf(
        context.packageName,
        SYSTEM_UI_PACKAGE,
    )

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT ->
                context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                    PackageManager.PERMISSION_GRANTED
            else -> false
        }
    }

    fun createUsageAccessSettingsIntent(): Intent {
        val packageScoped = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (packageScoped.resolveActivity(context.packageManager) != null) {
            packageScoped
        } else {
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    /**
     * Dynamically resolves accessible Digital Wellbeing or Xiaomi HyperOS usage dashboard intents
     * and launches the first launchable one, falling back to Usage Access settings if unavailable.
     */
    fun openDigitalWellbeingOrUsageAccess() {
        val candidates = resolveDigitalWellbeingCandidates()
        for (intent in candidates) {
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return
            }
        }
        runCatching { context.startActivity(createUsageAccessSettingsIntent()) }
    }

    private fun resolveDigitalWellbeingCandidates(): List<Intent> {
        val pm = context.packageManager
        val candidates = ArrayList<Intent>(8)
        val seenComponents = HashSet<String>(8)

        fun addIfResolved(rawIntent: Intent?) {
            val intent = rawIntent ?: return
            val resolved: ResolveInfo = intent.resolveActivityInfo(pm, 0)?.let { activityInfo ->
                if (!activityInfo.exported) return
                ResolveInfo().apply { this.activityInfo = activityInfo }
            } ?: pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return

            val info = resolved.activityInfo ?: return
            if (!info.exported) return
            val componentKey = "${info.packageName}/${info.name}"
            if (seenComponents.add(componentKey)) {
                candidates.add(
                    Intent(intent).apply {
                        component = ComponentName(info.packageName, info.name)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }

        // Standard Digital Wellbeing action & launcher entry
        addIfResolved(Intent(ACTION_DIGITAL_WELLBEING))
        addIfResolved(pm.getLaunchIntentForPackage(GOOGLE_WELLBEING_PACKAGE))

        // Dynamic query of exported activities in Google Digital Wellbeing
        queryExportedActivities(pm, GOOGLE_WELLBEING_PACKAGE).forEach(::addIfResolved)

        // Known Google Digital Wellbeing settings/home components as verified fallbacks
        GOOGLE_WELLBEING_ACTIVITIES.forEach { className ->
            addIfResolved(
                Intent().setComponent(ComponentName(GOOGLE_WELLBEING_PACKAGE, className)),
            )
        }

        // Xiaomi HyperOS / MIUI Screen Time action & exported usage-stats activities
        addIfResolved(Intent(ACTION_MIUI_USAGE_STAT))
        queryExportedActivities(pm, XIAOMI_SETTINGS_PACKAGE)
            .sortedByDescending { candidate ->
                val cls = candidate.component?.className.orEmpty()
                cls.contains("UsageStats", ignoreCase = true) ||
                    cls.contains("Wellbeing", ignoreCase = true)
            }
            .forEach(::addIfResolved)

        XIAOMI_USAGE_ACTIVITIES.forEach { className ->
            addIfResolved(
                Intent().setComponent(ComponentName(XIAOMI_SETTINGS_PACKAGE, className)),
            )
        }

        return candidates
    }

    private fun queryExportedActivities(pm: PackageManager, packageName: String): List<Intent> {
        val mainMatches = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).setPackage(packageName),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        val viewMatches = pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW).setPackage(packageName),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        return (mainMatches + viewMatches)
            .mapNotNull { info ->
                val activity = info.activityInfo ?: return@mapNotNull null
                if (!activity.exported) return@mapNotNull null
                Intent(Intent.ACTION_MAIN).setComponent(ComponentName(activity.packageName, activity.name))
            }
    }

    suspend fun queryTodayScreenTime(): ScreenTimeState = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) {
            return@withContext ScreenTimeState(hasPermission = false, totalMinutes = 0L)
        }

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext ScreenTimeState(hasPermission = true, totalMinutes = 0L)

        val zoneId = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val startOfDayMillis = LocalDate.now(zoneId)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

        if (nowMillis <= startOfDayMillis) {
            return@withContext ScreenTimeState(hasPermission = true, totalMinutes = 0L)
        }

        val queryStartMillis = (startOfDayMillis - PRE_MIDNIGHT_LOOKBACK_MS).coerceAtLeast(0L)
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceCurrentlyUnlockedInteractive =
            (powerManager?.isInteractive ?: true) && (keyguardManager?.isKeyguardLocked != true)

        val totalMillis = aggregateTodayForegroundMillis(
            usageStatsManager = usageStatsManager,
            queryStartMillis = queryStartMillis,
            dayStartMillis = startOfDayMillis,
            dayEndMillis = nowMillis,
            isCurrentlyUnlockedInteractive = isDeviceCurrentlyUnlockedInteractive,
        )
        ScreenTimeState(
            hasPermission = true,
            totalMinutes = totalMillis / 60_000L,
        )
    }

    private fun aggregateTodayForegroundMillis(
        usageStatsManager: UsageStatsManager,
        queryStartMillis: Long,
        dayStartMillis: Long,
        dayEndMillis: Long,
        isCurrentlyUnlockedInteractive: Boolean,
    ): Long {
        val usageEvents = usageStatsManager.queryEvents(queryStartMillis, dayEndMillis) ?: return 0L
        val activeComponentCounts = HashMap<String, Int>(8)
        var totalActiveInstances = 0
        var isInteractive = false
        var isKeyguardShowing = false
        var sessionStartMillis = -1L
        var lastEventMillis = queryStartMillis
        var totalMillis = 0L

        fun addClippedSegment(segmentStart: Long, segmentEnd: Long) {
            if (segmentEnd <= dayStartMillis || segmentStart >= dayEndMillis) return
            val clippedStart = maxOf(segmentStart, dayStartMillis)
            val clippedEnd = minOf(segmentEnd, dayEndMillis)
            if (clippedEnd > clippedStart) {
                totalMillis += (clippedEnd - clippedStart)
            }
        }

        fun reconcileSessionState(atMillis: Long) {
            val shouldCount = isInteractive && !isKeyguardShowing && totalActiveInstances > 0
            if (shouldCount && sessionStartMillis < 0L) {
                sessionStartMillis = atMillis
            } else if (!shouldCount && sessionStartMillis >= 0L) {
                addClippedSegment(sessionStartMillis, atMillis)
                sessionStartMillis = -1L
            }
        }

        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val atMillis = maxOf(event.timeStamp, lastEventMillis)
            lastEventMillis = atMillis

            when (event.eventType) {
                EVENT_SCREEN_INTERACTIVE -> {
                    isInteractive = true
                    reconcileSessionState(atMillis)
                }
                EVENT_SCREEN_NON_INTERACTIVE -> {
                    isInteractive = false
                    activeComponentCounts.clear()
                    totalActiveInstances = 0
                    reconcileSessionState(atMillis)
                }
                EVENT_KEYGUARD_HIDDEN -> {
                    isKeyguardShowing = false
                    reconcileSessionState(atMillis)
                }
                EVENT_KEYGUARD_SHOWN -> {
                    isKeyguardShowing = true
                    activeComponentCounts.clear()
                    totalActiveInstances = 0
                    reconcileSessionState(atMillis)
                }
                EVENT_DEVICE_SHUTDOWN,
                EVENT_DEVICE_STARTUP,
                -> {
                    isInteractive = false
                    isKeyguardShowing = true
                    activeComponentCounts.clear()
                    totalActiveInstances = 0
                    reconcileSessionState(atMillis)
                }
                EVENT_ACTIVITY_RESUMED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg in excludedPackages) continue
                    val componentKey = "$pkg#${event.className ?: ""}"
                    activeComponentCounts[componentKey] = (activeComponentCounts[componentKey] ?: 0) + 1
                    totalActiveInstances++
                    reconcileSessionState(atMillis)
                }
                EVENT_ACTIVITY_PAUSED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg in excludedPackages) continue
                    val componentKey = "$pkg#${event.className ?: ""}"
                    val currentCount = activeComponentCounts[componentKey] ?: 0
                    if (currentCount > 0) {
                        if (currentCount == 1) {
                            activeComponentCounts.remove(componentKey)
                        } else {
                            activeComponentCounts[componentKey] = currentCount - 1
                        }
                        totalActiveInstances = (totalActiveInstances - 1).coerceAtLeast(0)
                        reconcileSessionState(atMillis)
                    }
                }
            }
        }

        if (sessionStartMillis >= 0L && isCurrentlyUnlockedInteractive) {
            addClippedSegment(sessionStartMillis, dayEndMillis)
        }
        return totalMillis
    }

    private companion object {
        const val PRE_MIDNIGHT_LOOKBACK_MS = 24L * 60L * 60L * 1000L
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"

        const val GOOGLE_WELLBEING_PACKAGE = "com.google.android.apps.wellbeing"
        const val XIAOMI_SETTINGS_PACKAGE = "com.xiaomi.misettings"
        const val ACTION_DIGITAL_WELLBEING = "android.settings.DIGITAL_WELLBEING"
        const val ACTION_MIUI_USAGE_STAT = "miui.intent.action.USAGE_STAT"

        val GOOGLE_WELLBEING_ACTIVITIES = listOf(
            "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity",
            "com.google.android.apps.wellbeing.ui.TopLevelSettingsActivity",
            "com.google.android.apps.wellbeing.home.ui.MainActivity",
        )

        val XIAOMI_USAGE_ACTIVITIES = listOf(
            "com.xiaomi.misettings.usagestats.UsageStatsMainActivity",
            "com.xiaomi.misettings.usagestats.home.ui.NewSubMainActivity",
        )

        // Verified UsageEvents.Event constants across API 26-35
        const val EVENT_ACTIVITY_RESUMED = 1
        const val EVENT_ACTIVITY_PAUSED = 2
        const val EVENT_SCREEN_INTERACTIVE = 15
        const val EVENT_SCREEN_NON_INTERACTIVE = 16
        const val EVENT_KEYGUARD_SHOWN = 17
        const val EVENT_KEYGUARD_HIDDEN = 18
        const val EVENT_DEVICE_SHUTDOWN = 26
        const val EVENT_DEVICE_STARTUP = 27
    }
}
