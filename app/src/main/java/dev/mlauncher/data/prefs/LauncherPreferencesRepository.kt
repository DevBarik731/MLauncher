package dev.mlauncher.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mlauncher_preferences",
)

enum class HomeSlotGroup {
    TEXT_LIST,
    PETAL_GRID,
}

enum class LauncherThemeMode(
    val id: String,
    val displayName: String,
    val subtitle: String,
) {
    BASE_DARK("current", "Base Dark", "Minimal dark & pastel"),
    BASE_LIGHT("light", "Base Light", "Bright minimalist light mode"),
    DARK_COFFEE("dark_coffee", "Dark Coffee", "Warm espresso & caramel"),
    MONOCHROME("monochrome", "Monochrome", "Pure black & white grayscale"),
    DYNAMIC_DARK("dynamic_dark", "Dynamic Dark", "Dark neutral & wallpaper accents"),
    DYNAMIC_LIGHT("dynamic_light", "Dynamic Light", "Clean white & pastel accents");

    companion object {
        fun fromId(id: String?): LauncherThemeMode = when (id) {
            "current", "base_dark" -> BASE_DARK
            "light", "base_light" -> BASE_LIGHT
            "dark_coffee" -> DARK_COFFEE
            "monochrome" -> MONOCHROME
            "dynamic_wallpaper", "dynamic_dark" -> DYNAMIC_DARK
            "dynamic_light" -> DYNAMIC_LIGHT
            else -> BASE_DARK
        }
    }
}

/**
 * Central registry of configurable Home Screen widgets.
 * New widgets added here automatically appear in Home Settings and default to visible.
 */
enum class HomeWidgetId(
    val key: String,
    val title: String,
    val description: String,
) {
    HERO_ARTWORK("hero_artwork", "Artwork & Clock", "Day/date artwork card with tap clock"),
    SCREEN_TIME("screen_time", "Screen Time", "Today's total device usage card"),
    TEXT_SHORTCUTS("text_shortcuts", "App Shortcut List", "Five lowercase home app links"),
    GREETING_CARD("greeting_card", "Greeting & Stats", "Personal greeting or battery summary"),
    BATTERY_CAPSULE("battery_capsule", "Battery Capsule", "Vertical battery indicator"),
    PETAL_GRID("petal_grid", "Quick Petal Grid", "2x2 monogram shortcut tiles");

    companion object {
        fun decodeHidden(keys: Set<String>?): Set<HomeWidgetId> {
            if (keys.isNullOrEmpty()) return emptySet()
            return keys.mapNotNull { key -> entries.firstOrNull { it.key == key } }.toSet()
        }

        fun encodeHidden(widgets: Set<HomeWidgetId>): Set<String> {
            return widgets.mapTo(LinkedHashSet(widgets.size)) { it.key }
        }
    }
}

enum class HeroArtworkPreset(val id: String, val displayName: String) {
    MINIMAL_DUSK("minimal_dusk", "Minimal Dusk"),
    BALCONY("balcony", "Balcony"),
    DUSK_WALK("dusk_walk", "Dusk Walk"),
    HORIZON("horizon", "Horizon"),
    CIRCUIT("circuit", "Circuit"),
    MEADOW("meadow", "Meadow"),
    SKY_BLOSSOM("sky_blossom", "Sky Blossom"),
    SUNFLOWER_HALO("sunflower_halo", "Sunflower Halo"),
    PETALS_BREEZE("petals_breeze", "Petals Breeze"),
    OCEAN_SUNLIGHT("ocean_sunlight", "Ocean Sunlight"),
    CRIMSON_GIFT("crimson_gift", "Crimson Gift"),
    EVENING_BRIDGE("evening_bridge", "Evening Bridge"),
    SHRINE_PEAK("shrine_peak", "Shrine Peak"),
    BUS_STOP("bus_stop", "Bus Stop"),
    AMBER_GAZE("amber_gaze", "Amber Gaze"),
    NEON_CITY("neon_city", "Neon City");

    companion object {
        fun fromId(id: String?): HeroArtworkPreset {
            return entries.firstOrNull { it.id == id } ?: MINIMAL_DUSK
        }
    }
}

/**
 * Pure dynamic artwork rotation helpers avoiding consecutive repeats.
 */
object HeroArtworkRotator {
    const val MIN_INTERVAL_MINUTES: Int = 30
    const val DEFAULT_INTERVAL_MINUTES: Int = 60
    const val MAX_INTERVAL_MINUTES: Int = 12 * 60
    const val ROTATION_INTERVAL_MS: Long = DEFAULT_INTERVAL_MINUTES * 60L * 1000L

    val INTERVAL_STEPS_MINUTES: List<Int> = listOf(
        30, 60, 120, 180, 240, 300, 360, 420, 480, 540, 600, 660, 720,
    )

    fun normalizeIntervalMinutes(minutes: Int): Int {
        val clamped = minutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
        return INTERVAL_STEPS_MINUTES.minByOrNull { kotlin.math.abs(it - clamped) }
            ?: DEFAULT_INTERVAL_MINUTES
    }

    fun intervalIndexForMinutes(minutes: Int): Int {
        val normalized = normalizeIntervalMinutes(minutes)
        return INTERVAL_STEPS_MINUTES.indexOf(normalized).coerceAtLeast(0)
    }

    fun intervalMillis(intervalMinutes: Int): Long {
        return normalizeIntervalMinutes(intervalMinutes) * 60L * 1000L
    }

    fun formatInterval(intervalMinutes: Int): String {
        val normalized = normalizeIntervalMinutes(intervalMinutes)
        return if (normalized < 60) {
            "$normalized min"
        } else {
            val hours = normalized / 60
            val remMinutes = normalized % 60
            if (remMinutes == 0) "$hours hr" else "$hours hr $remMinutes min"
        }
    }

    fun isRotationDue(
        lastRotatedAtMillis: Long,
        nowMillis: Long,
        intervalMillis: Long = ROTATION_INTERVAL_MS,
    ): Boolean {
        if (lastRotatedAtMillis <= 0L) return false
        if (nowMillis < lastRotatedAtMillis) return false
        return (nowMillis - lastRotatedAtMillis) >= intervalMillis.coerceAtLeast(MIN_INTERVAL_MINUTES * 60L * 1000L)
    }

    fun pickNextRandom(
        current: HeroArtworkPreset,
        presets: List<HeroArtworkPreset> = HeroArtworkPreset.entries,
        random: Random = Random.Default,
    ): HeroArtworkPreset {
        if (presets.size <= 1) return presets.firstOrNull() ?: current
        val candidates = presets.filter { it != current }
        if (candidates.isEmpty()) return current
        return candidates[random.nextInt(candidates.size)]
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
    val heroArtworkLastRotatedAtMillis: Long = 0L,
    val dynamicArtworkEnabled: Boolean = true,
    val artworkIntervalMinutes: Int = HeroArtworkRotator.DEFAULT_INTERVAL_MINUTES,
    val showClockInHeroCard: Boolean = false,
    val showBatteryStatsCard: Boolean = false,
    val greetingName: String = "friend",
    val themeMode: LauncherThemeMode = LauncherThemeMode.BASE_DARK,
    val hiddenWidgets: Set<HomeWidgetId> = emptySet(),
    val screenTimeEnabled: Boolean = true,
    val showScreenTimeOnLeftPage: Boolean = false,
    val musicPlayerEnabled: Boolean = true,
    val musicDynamicColorEnabled: Boolean = true,
    val wallpaperBlurDp: Float = 0f,
    val artworkBlurDp: Float = 0f,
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
            heroArtworkLastRotatedAtMillis = prefs[Keys.HERO_ARTWORK_ROTATION_AT] ?: 0L,
            dynamicArtworkEnabled = prefs[Keys.DYNAMIC_ARTWORK_ENABLED] ?: true,
            artworkIntervalMinutes = HeroArtworkRotator.normalizeIntervalMinutes(
                prefs[Keys.ARTWORK_INTERVAL_MINUTES] ?: HeroArtworkRotator.DEFAULT_INTERVAL_MINUTES,
            ),
            showClockInHeroCard = prefs[Keys.SHOW_CLOCK_IN_HERO] ?: false,
            showBatteryStatsCard = prefs[Keys.SHOW_BATTERY_STATS] ?: false,
            greetingName = prefs[Keys.GREETING_NAME]?.takeIf { it.isNotBlank() } ?: "friend",
            themeMode = LauncherThemeMode.fromId(prefs[Keys.THEME_MODE]),
            hiddenWidgets = HomeWidgetId.decodeHidden(prefs[Keys.HIDDEN_HOME_WIDGETS]),
            screenTimeEnabled = prefs[Keys.SCREEN_TIME_ENABLED] ?: true,
            showScreenTimeOnLeftPage = prefs[Keys.SHOW_SCREEN_TIME_LEFT_PAGE] ?: false,
            musicPlayerEnabled = prefs[Keys.MUSIC_PLAYER_ENABLED] ?: true,
            musicDynamicColorEnabled = prefs[Keys.MUSIC_DYNAMIC_COLOR_ENABLED] ?: true,
            wallpaperBlurDp = (prefs[Keys.WALLPAPER_BLUR_DP] ?: 0f).coerceIn(0f, MAX_BLUR_DP),
            artworkBlurDp = (prefs[Keys.ARTWORK_BLUR_DP] ?: 0f).coerceIn(0f, MAX_BLUR_DP),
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

    suspend fun setHeroArtworkWithTimestamp(preset: HeroArtworkPreset, rotatedAtMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.HERO_ARTWORK_PRESET] = preset.id
            prefs[Keys.HERO_ARTWORK_ROTATION_AT] = rotatedAtMillis
        }
    }

    suspend fun setDynamicArtworkEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_ARTWORK_ENABLED] = enabled
        }
    }

    suspend fun setArtworkIntervalMinutes(intervalMinutes: Int, resetAnchorMillis: Long? = null) {
        val normalized = HeroArtworkRotator.normalizeIntervalMinutes(intervalMinutes)
        dataStore.edit { prefs ->
            prefs[Keys.ARTWORK_INTERVAL_MINUTES] = normalized
            if (resetAnchorMillis != null) {
                prefs[Keys.HERO_ARTWORK_ROTATION_AT] = resetAnchorMillis
            }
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

    suspend fun setThemeMode(mode: LauncherThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.id
        }
    }

    suspend fun setWidgetVisibility(widget: HomeWidgetId, visible: Boolean) {
        dataStore.edit { prefs ->
            val current = HomeWidgetId.decodeHidden(prefs[Keys.HIDDEN_HOME_WIDGETS]).toMutableSet()
            if (visible) {
                current.remove(widget)
            } else {
                current.add(widget)
            }
            prefs[Keys.HIDDEN_HOME_WIDGETS] = HomeWidgetId.encodeHidden(current)
        }
    }

    suspend fun setScreenTimeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SCREEN_TIME_ENABLED] = enabled
        }
    }

    suspend fun setShowScreenTimeOnLeftPage(showOnLeftPage: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_SCREEN_TIME_LEFT_PAGE] = showOnLeftPage
        }
    }

    suspend fun setMusicPlayerEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MUSIC_PLAYER_ENABLED] = enabled
        }
    }

    suspend fun setMusicDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MUSIC_DYNAMIC_COLOR_ENABLED] = enabled
        }
    }

    suspend fun setWallpaperBlurDp(blurDp: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_BLUR_DP] = blurDp.coerceIn(0f, MAX_BLUR_DP)
        }
    }

    suspend fun setArtworkBlurDp(blurDp: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.ARTWORK_BLUR_DP] = blurDp.coerceIn(0f, MAX_BLUR_DP)
        }
    }

    companion object {
        const val MAX_BLUR_DP = 30f
    }

    private object Keys {
        val TEXT_LIST_APPS = stringPreferencesKey("text_list_apps")
        val PETAL_APPS = stringPreferencesKey("petal_apps")
        val HAS_SEEDED_HOME_V2 = booleanPreferencesKey("has_seeded_home_v2")
        val SHOW_WALLPAPER_SCRIM = booleanPreferencesKey("show_wallpaper_scrim")
        val SCRIM_OPACITY = floatPreferencesKey("scrim_opacity")
        val HERO_ARTWORK_PRESET = stringPreferencesKey("hero_artwork_preset")
        val HERO_ARTWORK_ROTATION_AT = longPreferencesKey("hero_artwork_rotation_at")
        val DYNAMIC_ARTWORK_ENABLED = booleanPreferencesKey("dynamic_artwork_enabled")
        val ARTWORK_INTERVAL_MINUTES = intPreferencesKey("artwork_interval_minutes")
        val SHOW_CLOCK_IN_HERO = booleanPreferencesKey("show_clock_in_hero")
        val SHOW_BATTERY_STATS = booleanPreferencesKey("show_battery_stats")
        val GREETING_NAME = stringPreferencesKey("greeting_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIDDEN_HOME_WIDGETS = stringSetPreferencesKey("hidden_home_widgets")
        val SCREEN_TIME_ENABLED = booleanPreferencesKey("screen_time_enabled")
        val SHOW_SCREEN_TIME_LEFT_PAGE = booleanPreferencesKey("show_screen_time_left_page")
        val MUSIC_PLAYER_ENABLED = booleanPreferencesKey("music_player_enabled")
        val MUSIC_DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("music_dynamic_color_enabled")
        val WALLPAPER_BLUR_DP = floatPreferencesKey("wallpaper_blur_dp")
        val ARTWORK_BLUR_DP = floatPreferencesKey("artwork_blur_dp")
    }
}
