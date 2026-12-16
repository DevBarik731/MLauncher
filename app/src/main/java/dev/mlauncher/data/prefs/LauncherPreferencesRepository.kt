package dev.mlauncher.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mlauncher_preferences",
)

enum class HomeSlotGroup {
    TEXT_LIST,
    PETAL_GRID,
}

enum class HeroArtworkPreset(val id: String, val displayName: String) {
    MINIMAL_DUSK("minimal_dusk", "Minimal Dusk"),
    BALCONY("balcony", "Balcony"),
    DUSK_WALK("dusk_walk", "Dusk Walk"),
    HORIZON("horizon", "Horizon"),
    CIRCUIT("circuit", "Circuit"),
    MEADOW("meadow", "Meadow");

    companion object {
        fun fromId(id: String?): HeroArtworkPreset {
            return entries.firstOrNull { it.id == id } ?: MINIMAL_DUSK
        }
    }
}

/**
 * Persistent launcher settings stored via Jetpack DataStore.
 */
@Immutable
data class LauncherPreferences(
    val textListAppKeys: List<String> = emptyList(),
    val petalAppKeys: List<String> = emptyList(),
    val showWallpaperScrim: Boolean = true,
    val scrimOpacity: Float = 0.92f,
    val heroArtworkPreset: HeroArtworkPreset = HeroArtworkPreset.MINIMAL_DUSK,
    val showClockInHeroCard: Boolean = false,
    val showBatteryStatsCard: Boolean = false,
    val greetingName: String = "friend",
)

/**
 * Pure encoding/decoding and slot-mutation helpers so preference logic can be tested on the JVM.
 */
object PinnedAppsCodec {
    private const val DELIMITER = "\n"

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun encode(keys: List<String>): String {
        return keys
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(DELIMITER)
    }

    fun togglePin(current: List<String>, stableKey: String, maxPinned: Int = 8): List<String> {
        if (stableKey in current) {
            return current.filterNot { it == stableKey }
        }
        return (current + stableKey).takeLast(maxPinned)
    }

    fun replaceAt(current: List<String>, index: Int, newKey: String, maxSize: Int): List<String> {
        if (index < 0 || index >= maxSize) return current
        val mutable = current.toMutableList()
        val existingIdx = mutable.indexOf(newKey)
        if (existingIdx in mutable.indices && existingIdx != index && index < mutable.size) {
            // Swap when moving an already-assigned app to another slot in the same group.
            val previous = mutable[index]
            mutable[index] = newKey
            mutable[existingIdx] = previous
            return mutable
        }
        if (index < mutable.size) {
            mutable[index] = newKey
        } else {
            mutable.add(newKey)
        }
        return mutable.distinct().take(maxSize)
    }
}

class LauncherPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.launcherDataStore)

    val preferences: Flow<LauncherPreferences> = dataStore.data.map { prefs ->
        LauncherPreferences(
            textListAppKeys = PinnedAppsCodec.decode(prefs[Keys.TEXT_LIST_APPS]),
            petalAppKeys = PinnedAppsCodec.decode(prefs[Keys.PETAL_APPS]),
            showWallpaperScrim = prefs[Keys.SHOW_WALLPAPER_SCRIM] ?: true,
            scrimOpacity = (prefs[Keys.SCRIM_OPACITY] ?: 0.92f).coerceIn(0f, 1f),
            heroArtworkPreset = HeroArtworkPreset.fromId(prefs[Keys.HERO_ARTWORK_PRESET]),
            showClockInHeroCard = prefs[Keys.SHOW_CLOCK_IN_HERO] ?: false,
            showBatteryStatsCard = prefs[Keys.SHOW_BATTERY_STATS] ?: false,
            greetingName = prefs[Keys.GREETING_NAME]?.takeIf { it.isNotBlank() } ?: "friend",
        )
    }

    suspend fun seedInitialHomeLayoutIfNeeded(
        textListKeys: List<String>,
        petalKeys: List<String>,
    ) {
        dataStore.edit { prefs ->
            if (prefs[Keys.HAS_SEEDED_HOME_V2] == true) return@edit
            if (textListKeys.isNotEmpty()) {
                prefs[Keys.TEXT_LIST_APPS] = PinnedAppsCodec.encode(textListKeys)
            }
            if (petalKeys.isNotEmpty()) {
                prefs[Keys.PETAL_APPS] = PinnedAppsCodec.encode(petalKeys)
            }
            prefs[Keys.HAS_SEEDED_HOME_V2] = true
        }
    }

    suspend fun assignSlotApp(group: HomeSlotGroup, index: Int, stableKey: String) {
        val (prefKey, maxSize) = when (group) {
            HomeSlotGroup.TEXT_LIST -> Keys.TEXT_LIST_APPS to 5
            HomeSlotGroup.PETAL_GRID -> Keys.PETAL_APPS to 4
        }
        dataStore.edit { prefs ->
            val current = PinnedAppsCodec.decode(prefs[prefKey])
            val updated = PinnedAppsCodec.replaceAt(current, index, stableKey, maxSize)
            prefs[prefKey] = PinnedAppsCodec.encode(updated)
        }
    }

    suspend fun setHeroArtworkPreset(preset: HeroArtworkPreset) {
        dataStore.edit { prefs ->
            prefs[Keys.HERO_ARTWORK_PRESET] = preset.id
        }
    }

    suspend fun setShowClockInHeroCard(showClock: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_CLOCK_IN_HERO] = showClock
        }
    }

    suspend fun toggleGreetingCardMode() {
        dataStore.edit { prefs ->
            val current = prefs[Keys.SHOW_BATTERY_STATS] ?: false
            prefs[Keys.SHOW_BATTERY_STATS] = !current
        }
    }

    suspend fun setGreetingName(name: String) {
        val cleaned = name.trim().take(24).ifEmpty { "friend" }
        dataStore.edit { prefs ->
            prefs[Keys.GREETING_NAME] = cleaned
        }
    }

    private object Keys {
        val TEXT_LIST_APPS = stringPreferencesKey("text_list_apps")
        val PETAL_APPS = stringPreferencesKey("petal_apps")
        val HAS_SEEDED_HOME_V2 = booleanPreferencesKey("has_seeded_home_v2")
        val SHOW_WALLPAPER_SCRIM = booleanPreferencesKey("show_wallpaper_scrim")
        val SCRIM_OPACITY = floatPreferencesKey("scrim_opacity")
        val HERO_ARTWORK_PRESET = stringPreferencesKey("hero_artwork_preset")
        val SHOW_CLOCK_IN_HERO = booleanPreferencesKey("show_clock_in_hero")
        val SHOW_BATTERY_STATS = booleanPreferencesKey("show_battery_stats")
        val GREETING_NAME = stringPreferencesKey("greeting_name")
    }
}
