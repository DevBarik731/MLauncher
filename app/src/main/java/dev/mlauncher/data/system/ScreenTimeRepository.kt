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
import android.util.LruCache
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.HashMap
import kotlin.math.roundToInt

@Immutable
data class ScreenTimeState(
    val hasPermission: Boolean = false,
    val totalMinutes: Long = 0L,
)

@Immutable
data class AppUsageStat(
    val packageName: String,
    val appName: String,
    val durationMillis: Long,
    val percentageOfTotal: Int,
)

@Immutable
data class LeftPageScreenTimeState(
    val hasPermission: Boolean = false,
    val todayMinutes: Long = 0L,
    val yesterdayMinutes: Long? = null,
    val hourlyMinutesToday: List<Long> = EMPTY_HOURLY_LIST,
    val topAppsToday: List<AppUsageStat> = emptyList(),
)

private val EMPTY_HOURLY_LIST: List<Long> = List(24) { 0L }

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

    fun formatDurationMillis(durationMillis: Long): String {
        val clamped = durationMillis.coerceAtLeast(0L)
        if (clamped in 1_000L..59_999L) return "< 1m"
        return formatMinutes(clamped / 60_000L)
    }

    fun formatDeltaVsYesterday(todayMinutes: Long, yesterdayMinutes: Long?): String? {
        val yesterday = yesterdayMinutes ?: return null
        val diff = todayMinutes - yesterday
        return when {
            diff > 0L -> "+${formatMinutes(diff)} vs yesterday"
            diff < 0L -> "-${formatMinutes(-diff)} vs yesterday"
            else -> "Same as yesterday"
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

    private data class CachedYesterday(
        val todayDate: LocalDate,
        val yesterdayMinutes: Long?,
    )

    private data class DayAggregationResult(
        val totalMillis: Long,
        val hasAnyEvents: Boolean,
        val hourlyMillis: LongArray,
        val packageMillis: Map<String, Long>,
    )

    private val historyLock = Any()
    private var cachedYesterday: CachedYesterday? = null
    private val appLabelCache = LruCache<String, String>(48)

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
            invalidateHistoryCache()
            return@withContext ScreenTimeState(hasPermission = false, totalMinutes = 0L)
        }

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext ScreenTimeState(hasPermission = true, totalMinutes = 0L)

        val zoneId = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now(zoneId)
        val startOfDayMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()

        if (nowMillis <= startOfDayMillis) {
            return@withContext ScreenTimeState(hasPermission = true, totalMinutes = 0L)
        }

        val todayAgg = aggregateDayEvents(
            usageStatsManager = usageStatsManager,
            dayStartMillis = startOfDayMillis,
            dayEndMillis = nowMillis,
            zoneId = zoneId,
            isCurrentOngoingDay = true,
            collectDetails = false,
        )
        ScreenTimeState(
            hasPermission = true,
            totalMinutes = todayAgg.totalMillis / 60_000L,
        )
    }

    suspend fun queryLeftPageScreenTime(): LeftPageScreenTimeState = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) {
            invalidateHistoryCache()
            return@withContext LeftPageScreenTimeState(hasPermission = false)
        }

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext LeftPageScreenTimeState(hasPermission = true)

        val zoneId = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now(zoneId)
        val startOfTodayMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val todayAgg = if (nowMillis > startOfTodayMillis) {
            aggregateDayEvents(
                usageStatsManager = usageStatsManager,
                dayStartMillis = startOfTodayMillis,
                dayEndMillis = nowMillis,
                zoneId = zoneId,
                isCurrentOngoingDay = true,
                collectDetails = true,
            )
        } else {
            emptyDayAggregation()
        }

        val yesterdayMinutes = getOrLoadYesterdayMinutes(usageStatsManager, today, zoneId)
        val topApps = buildTopApps(todayAgg.packageMillis, todayAgg.totalMillis)

        LeftPageScreenTimeState(
            hasPermission = true,
            todayMinutes = todayAgg.totalMillis / 60_000L,
            yesterdayMinutes = yesterdayMinutes,
            hourlyMinutesToday = todayAgg.hourlyMillis.map { it / 60_000L },
            topAppsToday = topApps,
        )
    }

    private fun invalidateHistoryCache() {
        synchronized(historyLock) {
            cachedYesterday = null
        }
    }

    private fun getOrLoadYesterdayMinutes(
        usageStatsManager: UsageStatsManager,
        today: LocalDate,
        zoneId: ZoneId,
    ): Long? {
        synchronized(historyLock) {
            val cached = cachedYesterday
            if (cached != null && cached.todayDate == today) {
                return cached.yesterdayMinutes
            }
        }
        val yesterday = today.minusDays(1)
        val dayStartMillis = yesterday.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayEndMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val agg = aggregateDayEvents(
            usageStatsManager = usageStatsManager,
            dayStartMillis = dayStartMillis,
            dayEndMillis = dayEndMillis,
            zoneId = zoneId,
            isCurrentOngoingDay = false,
            collectDetails = false,
        )
        val resolvedMinutes: Long? = if (agg.hasAnyEvents) {
            agg.totalMillis / 60_000L
        } else {
            val stats = runCatching {
                usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStartMillis, dayEndMillis)
            }.getOrNull().orEmpty()
            var fallbackMillis = 0L
            for (entry in stats) {
                val pkg = entry.packageName ?: continue
                if (pkg in excludedPackages) continue
                if (entry.lastTimeUsed < dayStartMillis || entry.firstTimeStamp >= dayEndMillis) continue
                fallbackMillis += entry.totalTimeInForeground.coerceAtLeast(0L)
            }
            if (fallbackMillis > 0L) fallbackMillis / 60_000L else null
        }

        synchronized(historyLock) {
            cachedYesterday = CachedYesterday(todayDate = today, yesterdayMinutes = resolvedMinutes)
        }
        return resolvedMinutes
    }

    private fun emptyDayAggregation(): DayAggregationResult = DayAggregationResult(
        totalMillis = 0L,
        hasAnyEvents = false,
        hourlyMillis = LongArray(24),
        packageMillis = emptyMap(),
    )

    private fun aggregateDayEvents(
        usageStatsManager: UsageStatsManager,
        dayStartMillis: Long,
        dayEndMillis: Long,
        zoneId: ZoneId,
        isCurrentOngoingDay: Boolean,
        collectDetails: Boolean,
    ): DayAggregationResult {
        val queryStartMillis = (dayStartMillis - PRE_MIDNIGHT_LOOKBACK_MS).coerceAtLeast(0L)
        val usageEvents = usageStatsManager.queryEvents(queryStartMillis, dayEndMillis)
            ?: return emptyDayAggregation()

        val isCurrentlyUnlockedInteractive = if (isCurrentOngoingDay) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            (powerManager?.isInteractive ?: true) && (keyguardManager?.isKeyguardLocked != true)
        } else {
            false
        }

        val activeComponentCounts = HashMap<String, Int>(8)
        val componentPackages = HashMap<String, String>(8)
        val packageMillis = if (collectDetails) HashMap<String, Long>(24) else null
        val hourlyMillis = if (collectDetails) LongArray(24) else LongArray(0)

        var totalActiveInstances = 0
        var activePackage: String? = null
        var isInteractive = false
        var isKeyguardShowing = false
        var sessionStartMillis = -1L
        var lastEventMillis = queryStartMillis
        var totalMillis = 0L
        var hasEventsInDay = false

        fun addClippedSegment(segmentStart: Long, segmentEnd: Long, pkg: String?) {
            if (segmentEnd <= dayStartMillis || segmentStart >= dayEndMillis) return
            val clippedStart = maxOf(segmentStart, dayStartMillis)
            val clippedEnd = minOf(segmentEnd, dayEndMillis)
            val duration = clippedEnd - clippedStart
            if (duration <= 0L) return

            totalMillis += duration
            if (collectDetails) {
                if (pkg != null && packageMillis != null) {
                    packageMillis[pkg] = (packageMillis[pkg] ?: 0L) + duration
                }
                var cursor = clippedStart
                while (cursor < clippedEnd) {
                    val zdt = Instant.ofEpochMilli(cursor).atZone(zoneId)
                    val hour = zdt.hour.coerceIn(0, 23)
                    val hourEnd = zdt.truncatedTo(ChronoUnit.HOURS)
                        .plusHours(1)
                        .toInstant()
                        .toEpochMilli()
                    val chunkEnd = minOf(clippedEnd, hourEnd)
                    val delta = (chunkEnd - cursor).coerceAtLeast(0L)
                    if (delta > 0L) {
                        hourlyMillis[hour] += delta
                        cursor = chunkEnd
                    } else {
                        break
                    }
                }
            }
        }

        fun reconcileSessionState(atMillis: Long, nextPackage: String? = activePackage) {
            val shouldCount = isInteractive && !isKeyguardShowing && totalActiveInstances > 0
            if (shouldCount && sessionStartMillis < 0L) {
                activePackage = nextPackage
                sessionStartMillis = atMillis
            } else if (!shouldCount && sessionStartMillis >= 0L) {
                addClippedSegment(sessionStartMillis, atMillis, activePackage)
                sessionStartMillis = -1L
                activePackage = null
            } else if (shouldCount && sessionStartMillis >= 0L && nextPackage != activePackage) {
                addClippedSegment(sessionStartMillis, atMillis, activePackage)
                activePackage = nextPackage
                sessionStartMillis = atMillis
            } else {
                activePackage = nextPackage
            }
        }

        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val atMillis = maxOf(event.timeStamp, lastEventMillis)
            lastEventMillis = atMillis
            if (atMillis in dayStartMillis..dayEndMillis) {
                hasEventsInDay = true
            }

            when (event.eventType) {
                EVENT_SCREEN_INTERACTIVE -> {
                    isInteractive = true
                    reconcileSessionState(atMillis)
                }
                EVENT_SCREEN_NON_INTERACTIVE -> {
                    isInteractive = false
                    reconcileSessionState(atMillis, null)
                    activeComponentCounts.clear()
                    componentPackages.clear()
                    totalActiveInstances = 0
                }
                EVENT_KEYGUARD_HIDDEN -> {
                    isKeyguardShowing = false
                    reconcileSessionState(atMillis)
                }
                EVENT_KEYGUARD_SHOWN -> {
                    isKeyguardShowing = true
                    reconcileSessionState(atMillis, null)
                    activeComponentCounts.clear()
                    componentPackages.clear()
                    totalActiveInstances = 0
                }
                EVENT_DEVICE_SHUTDOWN,
                EVENT_DEVICE_STARTUP,
                -> {
                    isInteractive = false
                    isKeyguardShowing = true
                    reconcileSessionState(atMillis, null)
                    activeComponentCounts.clear()
                    componentPackages.clear()
                    totalActiveInstances = 0
                }
                EVENT_ACTIVITY_RESUMED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg in excludedPackages) continue
                    val componentKey = "$pkg#${event.className ?: ""}"
                    activeComponentCounts[componentKey] = (activeComponentCounts[componentKey] ?: 0) + 1
                    componentPackages[componentKey] = pkg
                    totalActiveInstances++
                    reconcileSessionState(atMillis, pkg)
                }
                EVENT_ACTIVITY_PAUSED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg in excludedPackages) continue
                    val componentKey = "$pkg#${event.className ?: ""}"
                    val currentCount = activeComponentCounts[componentKey] ?: 0
                    if (currentCount > 0) {
                        if (currentCount == 1) {
                            activeComponentCounts.remove(componentKey)
                            componentPackages.remove(componentKey)
                        } else {
                            activeComponentCounts[componentKey] = currentCount - 1
                        }
                        totalActiveInstances = (totalActiveInstances - 1).coerceAtLeast(0)
                        val fallbackPkg = if (totalActiveInstances > 0) {
                            if (activePackage != pkg) activePackage else componentPackages.values.firstOrNull()
                        } else {
                            null
                        }
                        reconcileSessionState(atMillis, fallbackPkg)
                    }
                }
            }
        }

        if (sessionStartMillis >= 0L && isCurrentOngoingDay && isCurrentlyUnlockedInteractive) {
            addClippedSegment(sessionStartMillis, dayEndMillis, activePackage)
        }

        return DayAggregationResult(
            totalMillis = totalMillis,
            hasAnyEvents = hasEventsInDay,
            hourlyMillis = hourlyMillis,
            packageMillis = packageMillis ?: emptyMap(),
        )
    }

    private fun buildTopApps(
        packageMillis: Map<String, Long>,
        totalMillis: Long,
    ): List<AppUsageStat> {
        if (packageMillis.isEmpty()) return emptyList()
        val denominator = if (totalMillis > 0L) totalMillis.toDouble() else 1.0
        return packageMillis.entries
            .asSequence()
            .filter { it.value >= 1_000L }
            .sortedByDescending { it.value }
            .take(5)
            .map { (packageName, durationMillis) ->
                val pct = ((durationMillis.toDouble() / denominator) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
                AppUsageStat(
                    packageName = packageName,
                    appName = resolveAppLabel(packageName),
                    durationMillis = durationMillis,
                    percentageOfTotal = pct,
                )
            }
            .toList()
    }

    private fun resolveAppLabel(packageName: String): String {
        appLabelCache.get(packageName)?.let { return it }
        val pm = context.packageManager
        val appName = runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info)?.toString()?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        appLabelCache.put(packageName, appName)
        return appName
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
