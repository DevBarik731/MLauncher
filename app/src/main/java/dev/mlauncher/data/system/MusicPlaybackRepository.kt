package dev.mlauncher.data.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.ColorUtils
import dev.mlauncher.data.apps.IconBitmapSizing
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Immutable
data class AlbumArtAccentColors(
    val primaryArgb: Int,
    val secondaryArgb: Int,
)

@Immutable
data class MusicPlaybackState(
    val hasPermission: Boolean = false,
    val hasActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val playerName: String? = null,
    val albumArt: ImageBitmap? = null,
    val accentColors: AlbumArtAccentColors? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionUpdatedAtElapsedMs: Long = 0L,
    val playbackSpeed: Float = 0f,
    val canSkipPrevious: Boolean = false,
    val canSkipNext: Boolean = false,
    val canPlayPause: Boolean = false,
    val canSeek: Boolean = false,
)

object MusicTimeFormatter {
    fun formatMillis(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L)) / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}

/**
 * Observes active system media sessions via [MediaSessionManager] using Notification Listener access,
 * extracts/caches album artwork on [Dispatchers.IO], and dispatches transport controls safely.
 */
class MusicPlaybackRepository(private val context: Context) {

    private val listenerComponent = ComponentName(context, MLauncherNotificationListener::class.java)
    private val mediaSessionManager: MediaSessionManager? =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private val appLabelCache = LruCache<String, String>(24)
    private val albumArtCache = LruCache<String, ImageBitmap>(6)
    private val accentColorsCache = LruCache<String, AlbumArtAccentColors>(6)

    @Volatile
    private var currentController: MediaController? = null

    fun hasNotificationListenerPermission(): Boolean {
        val enabledPackages = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context)
        }.getOrDefault(emptySet())
        if (context.packageName in enabledPackages) {
            return true
        }
        val flat = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        }.getOrNull().orEmpty()
        return flat.split(':').any { entry ->
            val parsed = ComponentName.unflattenFromString(entry)
            parsed == listenerComponent || parsed?.packageName == context.packageName
        }
    }

    fun createNotificationListenerSettingsIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    listenerComponent.flattenToString(),
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (detail.resolveActivity(context.packageManager) != null) {
                return detail
            }
        }
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun observeMusicState(): Flow<MusicPlaybackState> = callbackFlow {
        val mainHandler = Handler(Looper.getMainLooper())
        var activeControllers: List<MediaController> = emptyList()
        var publishJob: Job? = null

        val controllerCallback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                schedulePublish()
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                schedulePublish()
            }

            override fun onSessionDestroyed() {
                schedulePublish()
            }
        }

        fun unregisterAllCallbacks() {
            for (controller in activeControllers) {
                runCatching { controller.unregisterCallback(controllerCallback) }
            }
            activeControllers = emptyList()
            currentController = null
        }

        fun rebindControllers(controllers: List<MediaController>) {
            unregisterAllCallbacks()
            activeControllers = controllers
            for (controller in controllers) {
                runCatching { controller.registerCallback(controllerCallback, mainHandler) }
            }
            schedulePublish()
        }

        fun schedulePublishFromManager() {
            if (!hasNotificationListenerPermission()) {
                unregisterAllCallbacks()
                publishJob?.cancel()
                trySend(MusicPlaybackState(hasPermission = false))
                return
            }
            val manager = mediaSessionManager ?: run {
                trySend(MusicPlaybackState(hasPermission = true, hasActiveSession = false))
                return
            }
            val sessions = runCatching {
                manager.getActiveSessions(listenerComponent)
            }.getOrElse { error ->
                if (error is SecurityException) {
                    unregisterAllCallbacks()
                    trySend(MusicPlaybackState(hasPermission = false))
                    return
                }
                emptyList()
            }
            rebindControllers(sessions)
        }

        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            if (!hasNotificationListenerPermission()) {
                unregisterAllCallbacks()
                publishJob?.cancel()
                trySend(MusicPlaybackState(hasPermission = false))
            } else {
                rebindControllers(controllers.orEmpty())
            }
        }

        // Local inner helper bound to current callbackFlow scope
        fun emitSnapshotAsync() {
            publishJob?.cancel()
            publishJob = launch(Dispatchers.IO) {
                if (!hasNotificationListenerPermission()) {
                    trySend(MusicPlaybackState(hasPermission = false))
                    return@launch
                }
                val selected = pickPrimaryController(activeControllers)
                currentController = selected
                if (selected == null) {
                    trySend(MusicPlaybackState(hasPermission = true, hasActiveSession = false))
                    return@launch
                }
                trySend(buildStateFromController(selected))
            }
        }

        // Re-assign schedulePublish lambda once defined cleanly via local holder object
        publishTrigger = { emitSnapshotAsync() }

        val manager = mediaSessionManager
        var listenerRegistered = false
        if (manager != null && hasNotificationListenerPermission()) {
            runCatching {
                manager.addOnActiveSessionsChangedListener(
                    sessionsListener,
                    listenerComponent,
                    mainHandler,
                )
                listenerRegistered = true
            }
        }

        schedulePublishFromManager()

        awaitClose {
            publishJob?.cancel()
            publishTrigger = null
            if (listenerRegistered && manager != null) {
                runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
            }
            unregisterAllCallbacks()
        }
    }.distinctUntilChanged()

    @Volatile
    private var publishTrigger: (() -> Unit)? = null

    private fun schedulePublish() {
        publishTrigger?.invoke()
    }

    fun skipToPrevious() {
        val controller = currentController ?: return
        runCatching { controller.transportControls.skipToPrevious() }
    }

    fun togglePlayPause() {
        val controller = currentController ?: return
        runCatching {
            val state = controller.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
    }

    fun skipToNext() {
        val controller = currentController ?: return
        runCatching { controller.transportControls.skipToNext() }
    }

    fun seekTo(positionMs: Long) {
        val controller = currentController ?: return
        runCatching { controller.transportControls.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    private fun pickPrimaryController(controllers: List<MediaController>): MediaController? {
        if (controllers.isEmpty()) return null
        val ownPackage = context.packageName
        val candidates = controllers.filter { runCatching { it.packageName != ownPackage }.getOrDefault(false) }
        if (candidates.isEmpty()) return null

        return candidates.maxWithOrNull(
            compareBy<MediaController>(
                { priorityForState(runCatching { it.playbackState?.state }.getOrNull()) },
                { hasUsableMetadata(runCatching { it.metadata }.getOrNull()) },
                { runCatching { it.playbackState?.lastPositionUpdateTime ?: 0L }.getOrDefault(0L) },
            ),
        )?.takeIf { selected ->
            val state = runCatching { selected.playbackState?.state }.getOrNull()
            val hasMeta = hasUsableMetadata(runCatching { selected.metadata }.getOrNull())
            val isStopped = state == null ||
                state == PlaybackState.STATE_NONE ||
                state == PlaybackState.STATE_STOPPED
            !(isStopped && !hasMeta)
        }
    }

    private fun priorityForState(state: Int?): Int = when (state) {
        PlaybackState.STATE_PLAYING -> 4
        PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_CONNECTING,
        PlaybackState.STATE_SKIPPING_TO_NEXT,
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
        -> 3
        PlaybackState.STATE_PAUSED,
        PlaybackState.STATE_REWINDING,
        PlaybackState.STATE_FAST_FORWARDING,
        -> 2
        PlaybackState.STATE_STOPPED -> 1
        else -> 0
    }

    private fun hasUsableMetadata(metadata: MediaMetadata?): Boolean {
        if (metadata == null) return false
        val title = metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
        return !title.isNullOrBlank()
    }

    private suspend fun buildStateFromController(controller: MediaController): MusicPlaybackState =
        withContext(Dispatchers.IO) {
            val pkg = runCatching { controller.packageName }.getOrNull().orEmpty()
            val playback = runCatching { controller.playbackState }.getOrNull()
            val metadata = runCatching { controller.metadata }.getOrNull()

            val stateCode = playback?.state ?: PlaybackState.STATE_NONE
            val isStopped = stateCode == PlaybackState.STATE_NONE ||
                stateCode == PlaybackState.STATE_STOPPED ||
                stateCode == PlaybackState.STATE_ERROR
            val hasTitle = hasUsableMetadata(metadata)

            if (isStopped && !hasTitle) {
                return@withContext MusicPlaybackState(hasPermission = true, hasActiveSession = false)
            }

            val title = metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                    ?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                    ?.takeIf { it.isNotBlank() }

            val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)
                ?.coerceAtLeast(0L) ?: 0L
            val rawPos = playback?.position?.coerceAtLeast(0L) ?: 0L
            val positionMs = if (durationMs > 0L) rawPos.coerceAtMost(durationMs) else rawPos
            val updatedAtElapsed = playback?.lastPositionUpdateTime?.takeIf { it > 0L }
                ?: SystemClock.elapsedRealtime()
            val isPlaying = stateCode == PlaybackState.STATE_PLAYING ||
                stateCode == PlaybackState.STATE_BUFFERING
            val speed = if (isPlaying) {
                playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f
            } else {
                0f
            }

            val actions = playback?.actions ?: 0L
            val canPrev = actions == 0L || (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L
            val canNext = actions == 0L || (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L
            val canPlayPause = actions == 0L || (
                actions and (
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE
                    )
                ) != 0L
            val canSeek = durationMs > 0L && (
                actions == 0L || (actions and PlaybackState.ACTION_SEEK_TO) != 0L
                )

            val albumName = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
            val (albumArt, accentColors) = resolveAlbumArtAndAccent(
                packageName = pkg,
                title = title.orEmpty(),
                artist = artist.orEmpty(),
                album = albumName,
                metadata = metadata,
            )
            val playerName = resolveAppLabel(pkg)

            MusicPlaybackState(
                hasPermission = true,
                hasActiveSession = !isStopped || isPlaying,
                isPlaying = isPlaying,
                title = title,
                artist = artist,
                playerName = playerName,
                albumArt = albumArt,
                accentColors = accentColors,
                durationMs = durationMs,
                positionMs = positionMs,
                positionUpdatedAtElapsedMs = updatedAtElapsed,
                playbackSpeed = speed,
                canSkipPrevious = canPrev,
                canSkipNext = canNext,
                canPlayPause = canPlayPause,
                canSeek = canSeek,
            )
        }

    private fun resolveAlbumArtAndAccent(
        packageName: String,
        title: String,
        artist: String,
        album: String,
        metadata: MediaMetadata?,
    ): Pair<ImageBitmap?, AlbumArtAccentColors?> {
        if (metadata == null) return null to null
        val uriString = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

        if (!uriString.isNullOrBlank()) {
            val uriCacheKey = "$packageName|$title|$artist|$album|$uriString|uri"
            val cachedUriArt = albumArtCache.get(uriCacheKey)
            val cachedUriAccent = accentColorsCache.get(uriCacheKey)
            if (cachedUriArt != null && cachedUriAccent != null) {
                return cachedUriArt to cachedUriAccent
            }
        }

        val embeddedBitmap = runCatching {
            metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }.getOrNull()

        val cacheKey = if (embeddedBitmap != null && !embeddedBitmap.isRecycled) {
            "$packageName|$title|$artist|$album|${uriString.orEmpty()}|${embeddedBitmap.width}x${embeddedBitmap.height}"
        } else {
            "$packageName|$title|$artist|$album|${uriString.orEmpty()}|uri"
        }
        val cachedArt = albumArtCache.get(cacheKey)
        val cachedAccent = accentColorsCache.get(cacheKey)
        if (cachedArt != null && cachedAccent != null) {
            return cachedArt to cachedAccent
        }

        val resolvedBitmap: Bitmap? = when {
            embeddedBitmap != null && !embeddedBitmap.isRecycled -> downscaleBitmap(embeddedBitmap)
            !uriString.isNullOrBlank() -> decodeUriBitmap(uriString)
            else -> null
        }

        if (resolvedBitmap == null) return null to null

        resolvedBitmap.prepareToDraw()
        val imageBitmap = cachedArt ?: resolvedBitmap.asImageBitmap().also {
            albumArtCache.put(cacheKey, it)
        }
        val accentColors = cachedAccent ?: extractAccentColors(resolvedBitmap).also {
            accentColorsCache.put(cacheKey, it)
        }
        return imageBitmap to accentColors
    }

    /**
     * Samples a sparse grid from [bitmap] off the main thread to pick a primary & secondary accent.
     */
    private fun extractAccentColors(bitmap: Bitmap): AlbumArtAccentColors {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return AlbumArtAccentColors(DEFAULT_FALLBACK_PRIMARY, DEFAULT_FALLBACK_SECONDARY)
        }

        val stepX = max(1, width / SAMPLE_GRID_SIZE)
        val stepY = max(1, height / SAMPLE_GRID_SIZE)
        val binCount = 18
        val binScore = FloatArray(binCount)
        val binR = FloatArray(binCount)
        val binG = FloatArray(binCount)
        val binB = FloatArray(binCount)
        val binWeightSum = FloatArray(binCount)
        val hsl = FloatArray(3)

        var fallbackR = 0f
        var fallbackG = 0f
        var fallbackB = 0f
        var fallbackCount = 0

        var y = stepY / 2
        while (y < height) {
            var x = stepX / 2
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha >= 180) {
                    val r = (pixel ushr 16) and 0xFF
                    val g = (pixel ushr 8) and 0xFF
                    val b = pixel and 0xFF
                    ColorUtils.RGBToHSL(r, g, b, hsl)
                    val sat = hsl[1]
                    val light = hsl[2]
                    if (light in 0.14f..0.88f) {
                        fallbackR += r
                        fallbackG += g
                        fallbackB += b
                        fallbackCount++
                    }
                    if (sat >= 0.18f && light in 0.16f..0.84f) {
                        val bin = ((hsl[0] / 360f) * binCount).toInt().coerceIn(0, binCount - 1)
                        val lightBalance = 1f - abs(light - 0.54f) * 1.15f
                        val weight = (0.35f + sat * 1.65f) * lightBalance.coerceAtLeast(0.2f)
                        binScore[bin] += weight
                        binR[bin] += r * weight
                        binG[bin] += g * weight
                        binB[bin] += b * weight
                        binWeightSum[bin] += weight
                    }
                }
                x += stepX
            }
            y += stepY
        }

        var bestBin = -1
        var bestScore = 0f
        for (i in 0 until binCount) {
            if (binScore[i] > bestScore) {
                bestScore = binScore[i]
                bestBin = i
            }
        }

        val primaryArgb = if (bestBin >= 0 && binWeightSum[bestBin] > 0f) {
            val w = binWeightSum[bestBin]
            argbFromRgb(
                (binR[bestBin] / w).toInt(),
                (binG[bestBin] / w).toInt(),
                (binB[bestBin] / w).toInt(),
            )
        } else if (fallbackCount > 0) {
            argbFromRgb(
                (fallbackR / fallbackCount).toInt(),
                (fallbackG / fallbackCount).toInt(),
                (fallbackB / fallbackCount).toInt(),
            )
        } else {
            DEFAULT_FALLBACK_PRIMARY
        }

        var secondBin = -1
        var secondScore = 0f
        if (bestBin >= 0) {
            for (i in 0 until binCount) {
                val circularDiff = minOf(abs(i - bestBin), binCount - abs(i - bestBin))
                if (circularDiff >= 2 && binScore[i] > secondScore) {
                    secondScore = binScore[i]
                    secondBin = i
                }
            }
        }

        val secondaryArgb = if (secondBin >= 0 && binWeightSum[secondBin] > 0f) {
            val w = binWeightSum[secondBin]
            argbFromRgb(
                (binR[secondBin] / w).toInt(),
                (binG[secondBin] / w).toInt(),
                (binB[secondBin] / w).toInt(),
            )
        } else {
            ColorUtils.colorToHSL(primaryArgb, hsl)
            hsl[0] = (hsl[0] + 28f) % 360f
            hsl[1] = (hsl[1] * 0.85f).coerceIn(0.18f, 0.72f)
            hsl[2] = (hsl[2] + 0.08f).coerceIn(0.32f, 0.76f)
            ColorUtils.HSLToColor(hsl)
        }

        return AlbumArtAccentColors(
            primaryArgb = primaryArgb,
            secondaryArgb = secondaryArgb,
        )
    }

    private fun argbFromRgb(r: Int, g: Int, b: Int): Int {
        return (0xFF shl 24) or
            ((r.coerceIn(0, 255)) shl 16) or
            ((g.coerceIn(0, 255)) shl 8) or
            b.coerceIn(0, 255)
    }

    private fun downscaleBitmap(source: Bitmap): Bitmap {
        val (targetW, targetH) = IconBitmapSizing.computeBoundedSize(
            intrinsicWidth = source.width,
            intrinsicHeight = source.height,
            maxSizePx = MAX_ALBUM_ART_PX,
        )
        return if (source.width > targetW || source.height > targetH) {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        }
    }

    private fun decodeUriBitmap(uriString: String): Bitmap? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
        }
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= MAX_ALBUM_ART_PX ||
            bounds.outHeight / (sampleSize * 2) >= MAX_ALBUM_ART_PX
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()?.let(::downscaleBitmap)
    }

    private fun resolveAppLabel(packageName: String): String? {
        if (packageName.isBlank()) return null
        appLabelCache.get(packageName)?.let { return it }
        val label = runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info)?.toString()?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: return null
        appLabelCache.put(packageName, label)
        return label
    }

    private companion object {
        const val MAX_ALBUM_ART_PX = 512
        const val SAMPLE_GRID_SIZE = 24
        const val DEFAULT_FALLBACK_PRIMARY = 0xFFD9C5B2.toInt()
        const val DEFAULT_FALLBACK_SECONDARY = 0xFFB8A394.toInt()
    }
}
