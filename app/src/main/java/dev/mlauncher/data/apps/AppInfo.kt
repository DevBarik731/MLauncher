package dev.mlauncher.data.apps

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable

/**
 * Minimal pure-Kotlin projection of a launchable app for filtering, sorting, and pin resolution.
 */
interface LaunchableApp {
    val label: String
    val packageName: String
    val stableKey: String
}

/**
 * Represents a launchable Android application activity installed on the device.
 */
@Immutable
data class AppInfo(
    override val label: String,
    val componentName: ComponentName,
    val userHandle: UserHandle,
    override val stableKey: String,
) : LaunchableApp {
    override val packageName: String get() = componentName.packageName
    val className: String get() = componentName.className
}

/**
 * Pure filtering and ordering helpers for installed app catalogs.
 */
object AppCatalogFilters {

    /**
     * Filters apps by [query] (case-insensitive substring match against label or package name)
     * and preserves alphabetical ordering.
     */
    fun <T : LaunchableApp> filterAndSort(
        apps: List<T>,
        query: String,
    ): List<T> {
        val trimmed = query.trim()
        val sorted = apps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        if (trimmed.isEmpty()) return sorted
        return sorted.filter { app ->
            app.label.contains(trimmed, ignoreCase = true) ||
                app.packageName.contains(trimmed, ignoreCase = true)
        }
    }

    /**
     * Resolves pinned app entries in the user's preferred order, ignoring stale keys
     * for apps that are no longer installed.
     */
    fun <T : LaunchableApp> resolvePinnedApps(
        apps: List<T>,
        pinnedKeys: List<String>,
    ): List<T> {
        if (pinnedKeys.isEmpty() || apps.isEmpty()) return emptyList()
        val byStableKey = apps.associateBy { it.stableKey }
        val byPackage = apps.groupBy { it.packageName }
        val resolved = mutableListOf<T>()
        val seenKeys = mutableSetOf<String>()

        for (key in pinnedKeys) {
            val match = byStableKey[key] ?: byPackage[key]?.firstOrNull()
            if (match != null && seenKeys.add(match.stableKey)) {
                resolved.add(match)
            }
        }
        return resolved
    }
}
