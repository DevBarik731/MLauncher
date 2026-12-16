package dev.mlauncher.data.system

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

@Immutable
data class WallpaperColorSeed(
    val primaryArgb: Int,
    val secondaryArgb: Int? = null,
    val tertiaryArgb: Int? = null,
    val isLightWallpaper: Boolean = false,
)

/**
 * Extracts, caches, and observes device wallpaper colors locally via [WallpaperManager].
 * Invalidates cache only when the wallpaper ID changes or system color callbacks fire.
 */
class WallpaperThemeProvider(private val context: Context) {

    private val lock = Any()
    private var cachedWallpaperId: Int = UNINITIALIZED_WALLPAPER_ID
    private var cachedSeed: WallpaperColorSeed? = null
    private var hasCachedValue = false

    fun observeWallpaperColors(): Flow<WallpaperColorSeed?> = callbackFlow {
        val wallpaperManager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()

        trySend(readCurrentSeedInternal(wallpaperManager, forceRefresh = false))

        val handler = Handler(Looper.getMainLooper())
        val colorsListener = if (wallpaperManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    val updated = if (colors != null) {
                        val seed = toSeed(colors)
                        val currentId = readWallpaperId(wallpaperManager)
                        updateCache(currentId, seed)
                        seed
                    } else {
                        invalidateAndRead(wallpaperManager)
                    }
                    trySend(updated)
                }
            }
        } else {
            null
        }

        if (colorsListener != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                wallpaperManager?.addOnColorsChangedListener(colorsListener, handler)
            }
        }

        @Suppress("DEPRECATION")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(invalidateAndRead(wallpaperManager))
            }
        }
        @Suppress("DEPRECATION")
        val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )

        awaitClose {
            if (colorsListener != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching {
                    wallpaperManager?.removeOnColorsChangedListener(colorsListener)
                }
            }
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    fun readCurrentSeedNow(): WallpaperColorSeed? {
        val wallpaperManager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        return readCurrentSeedInternal(wallpaperManager, forceRefresh = false)
    }

    private fun invalidateAndRead(wallpaperManager: WallpaperManager?): WallpaperColorSeed? {
        synchronized(lock) {
            hasCachedValue = false
            cachedWallpaperId = UNINITIALIZED_WALLPAPER_ID
        }
        return readCurrentSeedInternal(wallpaperManager, forceRefresh = true)
    }

    private fun readCurrentSeedInternal(
        wallpaperManager: WallpaperManager?,
        forceRefresh: Boolean,
    ): WallpaperColorSeed? {
        if (wallpaperManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            return null
        }
        val currentId = readWallpaperId(wallpaperManager)
        synchronized(lock) {
            if (!forceRefresh && hasCachedValue && currentId >= 0 && currentId == cachedWallpaperId) {
                return cachedSeed
            }
        }

        val extracted = runCatching {
            val colors = wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: return@runCatching null
            toSeed(colors)
        }.getOrNull()

        updateCache(currentId, extracted)
        return extracted
    }

    private fun readWallpaperId(wallpaperManager: WallpaperManager): Int {
        return runCatching {
            wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        }.getOrDefault(UNINITIALIZED_WALLPAPER_ID)
    }

    private fun updateCache(wallpaperId: Int, seed: WallpaperColorSeed?) {
        synchronized(lock) {
            cachedWallpaperId = wallpaperId
            cachedSeed = seed
            hasCachedValue = true
        }
    }

    private fun toSeed(colors: WallpaperColors): WallpaperColorSeed {
        val primary = colors.primaryColor.toArgb()
        val secondary = colors.secondaryColor?.toArgb()
        val tertiary = colors.tertiaryColor?.toArgb()
        val hints = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            colors.colorHints
        } else {
            0
        }
        val supportsDarkText = (hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
        val supportsDarkTheme = (hints and WallpaperColors.HINT_SUPPORTS_DARK_THEME) != 0
        val isLight = when {
            supportsDarkText -> true
            supportsDarkTheme -> false
            else -> ColorUtils.calculateLuminance(primary) > 0.55
        }
        return WallpaperColorSeed(
            primaryArgb = primary,
            secondaryArgb = secondary,
            tertiaryArgb = tertiary,
            isLightWallpaper = isLight,
        )
    }

    private companion object {
        const val UNINITIALIZED_WALLPAPER_ID = -1
    }
}
