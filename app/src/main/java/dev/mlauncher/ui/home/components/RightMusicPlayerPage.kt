package dev.mlauncher.ui.home.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Movie
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.mlauncher.R
import dev.mlauncher.data.system.AlbumArtAccentColors
import dev.mlauncher.data.system.MusicPlaybackState
import dev.mlauncher.data.system.MusicTimeFormatter
import dev.mlauncher.ui.theme.LauncherThemePalette
import dev.mlauncher.ui.theme.LocalMLauncherPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private data class DecodedGifAnimation(
    val width: Int,
    val height: Int,
    val frames: List<ImageBitmap>,
    val frameDurationsMs: List<Int>,
)

/**
 * Decodes and caches the raw GIF frames once off the main thread so playback never re-reads disk
 * or keeps redundant copies in memory.
 */
private object BongocatGifCache {
    @Volatile
    private var cached: DecodedGifAnimation? = null

    fun getCached(): DecodedGifAnimation? = cached

    suspend fun load(resources: Resources, @RawRes resId: Int): DecodedGifAnimation? {
        cached?.let { return it }
        return withContext(Dispatchers.IO) {
            cached?.let { return@withContext it }
            val decoded = decodeGifFrames(resources, resId) ?: return@withContext null
            cached = decoded
            decoded
        }
    }

    @Suppress("DEPRECATION")
    private fun decodeGifFrames(resources: Resources, @RawRes resId: Int): DecodedGifAnimation? {
        val bytes = runCatching {
            resources.openRawResource(resId).use { it.readBytes() }
        }.getOrNull() ?: return null

        val movie = Movie.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val width = movie.width().coerceAtLeast(1)
        val height = movie.height().coerceAtLeast(1)
        val totalDuration = movie.duration().coerceAtLeast(0)
        val parsedDurations = parseGifFrameDurations(bytes)

        val frameTimestamps: List<Int>
        val durationsMs: List<Int>
        if (parsedDurations.size > 1 && totalDuration > 0) {
            var cursor = 0
            val timestamps = ArrayList<Int>(parsedDurations.size)
            for (d in parsedDurations) {
                val sampleAt = (cursor + d / 2).coerceIn(0, totalDuration - 1)
                timestamps.add(sampleAt)
                cursor += d
            }
            frameTimestamps = timestamps
            durationsMs = parsedDurations
        } else if (totalDuration > 0) {
            val step = 100
            val count = (totalDuration / step).coerceIn(1, 30)
            frameTimestamps = List(count) { idx -> (idx * step + step / 2).coerceAtMost(totalDuration - 1) }
            durationsMs = List(count) { step }
        } else {
            frameTimestamps = listOf(0)
            durationsMs = listOf(100)
        }

        val frames = ArrayList<ImageBitmap>(frameTimestamps.size)
        for (timeMs in frameTimestamps) {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(AndroidColor.TRANSPARENT)
            val canvas = AndroidCanvas(bitmap)
            movie.setTime(timeMs)
            movie.draw(canvas, 0f, 0f)
            bitmap.prepareToDraw()
            frames.add(bitmap.asImageBitmap())
        }

        return DecodedGifAnimation(
            width = width,
            height = height,
            frames = frames,
            frameDurationsMs = durationsMs,
        )
    }

    /**
     * Reads Graphic Control Extension (0x21 0xF9) frame delays from raw GIF87a/GIF89a bytes.
     */
    private fun parseGifFrameDurations(bytes: ByteArray): List<Int> {
        if (bytes.size < 14) return emptyList()
        val delays = ArrayList<Int>(4)
        var i = 0
        while (i + 7 < bytes.size) {
            if (bytes[i] == 0x21.toByte() &&
                bytes[i + 1] == 0xF9.toByte() &&
                bytes[i + 2] == 0x04.toByte() &&
                bytes[i + 7] == 0x00.toByte()
            ) {
                val lo = bytes[i + 4].toInt() and 0xFF
                val hi = bytes[i + 5].toInt() and 0xFF
                val centiseconds = (hi shl 8) or lo
                val ms = (centiseconds * 10).let { if (it <= 10) 100 else it }
                delays.add(ms)
                i += 8
            } else {
                i++
            }
        }
        return delays
    }
}

/**
 * Right-side home page containing MLauncher's Music Player widget:
 * centered square album artwork, song/artist metadata, interactive seekable progress bar,
 * and bottom control row ([Previous] [Play/Pause] [Next] [Bongo Cat GIF]).
 */
@Composable
fun RightMusicPlayerPage(
    state: MusicPlaybackState,
    isPageVisible: Boolean,
    dynamicColorEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekingChange: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val resolvedAccents = remember(
        dynamicColorEnabled,
        state.hasActiveSession,
        state.accentColors,
        palette.accentPrimary,
        palette.accentSecondary,
        palette.inkOnAccent,
        palette.surfaceCard,
    ) {
        resolvePlayerAccentColors(
            dynamicColorEnabled = dynamicColorEnabled,
            hasActiveSession = state.hasActiveSession,
            extracted = state.accentColors,
            palette = palette,
        )
    }

    val accentPrimary by animateColorAsState(
        targetValue = resolvedAccents.primary,
        animationSpec = tween(durationMillis = 420),
        label = "music_accent_primary",
    )
    val accentSecondary by animateColorAsState(
        targetValue = resolvedAccents.secondary,
        animationSpec = tween(durationMillis = 420),
        label = "music_accent_secondary",
    )
    val inkOnAccent by animateColorAsState(
        targetValue = resolvedAccents.inkOnPrimary,
        animationSpec = tween(durationMillis = 420),
        label = "music_ink_on_accent",
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onSeekingChange(false)
        }
    }

    val isActiveAndVisible = isPageVisible && isResumed

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceCard),
        ) {
            if (!state.hasPermission) {
                MediaAccessPromptContent(
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MusicPlayerHeader(
                        hasActiveSession = state.hasActiveSession,
                        isPlaying = state.isPlaying,
                        playerName = state.playerName,
                        accentPrimary = accentPrimary,
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // A. Centered Square Album Artwork
                    SquareAlbumArtwork(
                        albumArt = state.albumArt,
                        isPlaying = state.isPlaying,
                        accentPrimary = accentPrimary,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .sizeIn(maxWidth = 228.dp, maxHeight = 228.dp)
                            .aspectRatio(1f),
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // B. Song Information directly below artwork
                    SongMetadataSection(
                        hasActiveSession = state.hasActiveSession,
                        title = state.title,
                        artist = state.artist,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // C. Interactive Seekable Horizontal Playback Progress Bar
                    LinearPlaybackProgressBar(
                        hasActiveSession = state.hasActiveSession,
                        canSeek = state.canSeek,
                        isPlaying = state.isPlaying,
                        isTickerActive = isActiveAndVisible,
                        positionMs = state.positionMs,
                        positionUpdatedAtElapsedMs = state.positionUpdatedAtElapsedMs,
                        playbackSpeed = state.playbackSpeed,
                        durationMs = state.durationMs,
                        playedColor = accentPrimary,
                        trackColor = palette.surfaceElevated,
                        onSeekTo = onSeekTo,
                        onSeekingChange = onSeekingChange,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // D. Bottom Controls Row: [Previous] [Play/Pause] [Next] [Bongo Cat GIF]
                    PlaybackControlsRow(
                        hasActiveSession = state.hasActiveSession,
                        isPlaying = state.isPlaying,
                        canSkipPrevious = state.canSkipPrevious,
                        canPlayPause = state.canPlayPause,
                        canSkipNext = state.canSkipNext,
                        isActiveAndVisible = isActiveAndVisible,
                        accentPrimary = accentPrimary,
                        accentSecondary = accentSecondary,
                        inkOnAccent = inkOnAccent,
                        onPrevious = onPrevious,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicPlayerHeader(
    hasActiveSession: Boolean,
    isPlaying: Boolean,
    playerName: String?,
    accentPrimary: Color,
) {
    val palette = LocalMLauncherPalette.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.music_player_label),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
        )

        val badgeText = when {
            hasActiveSession && !playerName.isNullOrBlank() -> playerName
            hasActiveSession -> if (isPlaying) "Playing" else "Paused"
            else -> "Idle"
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.surfaceElevated)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (isPlaying) accentPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SongMetadataSection(
    hasActiveSession: Boolean,
    title: String?,
    artist: String?,
) {
    val palette = LocalMLauncherPalette.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = if (hasActiveSession) {
                title ?: "Unknown Track"
            } else {
                stringResource(R.string.music_idle_title)
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = if (hasActiveSession) {
                artist ?: "Unknown Artist"
            } else {
                stringResource(R.string.music_idle_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlaybackControlsRow(
    hasActiveSession: Boolean,
    isPlaying: Boolean,
    canSkipPrevious: Boolean,
    canPlayPause: Boolean,
    canSkipNext: Boolean,
    isActiveAndVisible: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    inkOnAccent: Color,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val palette = LocalMLauncherPalette.current
    val prevEnabled = hasActiveSession && canSkipPrevious
    val playEnabled = hasActiveSession && canPlayPause
    val nextEnabled = hasActiveSession && canSkipNext

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // 1. Previous Track
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.surfaceElevated)
                .alpha(if (prevEnabled) 1f else 0.42f)
                .clickable(enabled = prevEnabled, onClick = onPrevious),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = if (hasActiveSession) accentSecondary else palette.textSecondary,
                modifier = Modifier.size(23.dp),
            )
        }

        // 2. Play/Pause
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    if (hasActiveSession) {
                        accentPrimary
                    } else {
                        palette.surfaceElevated
                    },
                )
                .alpha(if (hasActiveSession) 1f else 0.45f)
                .clickable(enabled = playEnabled, onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) {
                    Icons.Rounded.Pause
                } else {
                    Icons.Rounded.PlayArrow
                },
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = if (hasActiveSession) {
                    inkOnAccent
                } else {
                    palette.textSecondary
                },
                modifier = Modifier.size(26.dp),
            )
        }

        // 3. Next Track
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.surfaceElevated)
                .alpha(if (nextEnabled) 1f else 0.42f)
                .clickable(enabled = nextEnabled, onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = if (hasActiveSession) accentSecondary else palette.textSecondary,
                modifier = Modifier.size(23.dp),
            )
        }

        // 4. Transparent Bongo Cat GIF blended directly into widget background
        BongoCatAnimationCanvas(
            shouldAnimate = hasActiveSession && isPlaying && isActiveAndVisible,
            hasActiveSession = hasActiveSession,
            modifier = Modifier
                .width(84.dp)
                .height(54.dp),
        )
    }
}

private data class ResolvedPlayerAccents(
    val primary: Color,
    val secondary: Color,
    val inkOnPrimary: Color,
)

private fun resolvePlayerAccentColors(
    dynamicColorEnabled: Boolean,
    hasActiveSession: Boolean,
    extracted: AlbumArtAccentColors?,
    palette: LauncherThemePalette,
): ResolvedPlayerAccents {
    if (!dynamicColorEnabled || !hasActiveSession || extracted == null) {
        return ResolvedPlayerAccents(
            primary = palette.accentPrimary,
            secondary = palette.accentSecondary,
            inkOnPrimary = palette.inkOnAccent,
        )
    }

    val surfaceArgb = palette.surfaceCard.toArgb()
    val darkSurface = ColorUtils.calculateLuminance(surfaceArgb) < 0.45

    val primaryArgb = adaptColorForSurfaceContrast(
        sourceArgb = extracted.primaryArgb,
        surfaceArgb = surfaceArgb,
        darkSurface = darkSurface,
        minContrast = 4.2,
    )
    val secondaryArgb = adaptColorForSurfaceContrast(
        sourceArgb = extracted.secondaryArgb,
        surfaceArgb = surfaceArgb,
        darkSurface = darkSurface,
        minContrast = 3.8,
    )

    val whiteContrast = ColorUtils.calculateContrast(AndroidColor.WHITE, primaryArgb)
    val blackContrast = ColorUtils.calculateContrast(AndroidColor.BLACK, primaryArgb)
    val inkColor = if (blackContrast >= whiteContrast) {
        Color(0xFF141414)
    } else {
        Color(0xFFFAFAFA)
    }

    return ResolvedPlayerAccents(
        primary = Color(primaryArgb),
        secondary = Color(secondaryArgb),
        inkOnPrimary = inkColor,
    )
}

private fun adaptColorForSurfaceContrast(
    sourceArgb: Int,
    surfaceArgb: Int,
    darkSurface: Boolean,
    minContrast: Double,
): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(sourceArgb, hsl)
    hsl[1] = hsl[1].coerceIn(0.24f, 0.78f)
    hsl[2] = if (darkSurface) {
        hsl[2].coerceIn(0.56f, 0.80f)
    } else {
        hsl[2].coerceIn(0.26f, 0.48f)
    }

    var candidate = ColorUtils.HSLToColor(hsl)
    var steps = 0
    while (ColorUtils.calculateContrast(candidate, surfaceArgb) < minContrast && steps < 10) {
        hsl[2] = if (darkSurface) {
            (hsl[2] + 0.045f).coerceAtMost(0.92f)
        } else {
            (hsl[2] - 0.045f).coerceAtLeast(0.14f)
        }
        candidate = ColorUtils.HSLToColor(hsl)
        steps++
    }
    return candidate
}

/**
 * Centered rounded-square album artwork with graceful idle/missing-art placeholder.
 */
@Composable
private fun SquareAlbumArtwork(
    albumArt: ImageBitmap?,
    isPlaying: Boolean,
    accentPrimary: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val artShape = RoundedCornerShape(20.dp)

    if (albumArt != null) {
        Image(
            bitmap = albumArt,
            contentDescription = "Album artwork",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(artShape),
        )
    } else {
        Box(
            modifier = modifier
                .clip(artShape)
                .background(palette.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        if (isPlaying) {
                            accentPrimary.copy(alpha = 0.20f)
                        } else {
                            palette.surfaceCard
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = if (isPlaying) accentPrimary else palette.textSecondary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

private data class OptimisticSeekAnchor(
    val targetMs: Long,
    val setAtElapsedMs: Long,
    val originPositionMs: Long,
    val originUpdatedAtElapsedMs: Long,
)

/**
 * Interactive seekable horizontal playback progress bar + isolated second-precision time readout.
 * Periodic ticks & scrub drags update only Canvas draw-phase state and elapsed seconds without
 * recomposing the outer Music Player layout or artwork, and seek IPC fires once on release.
 */
@Composable
private fun LinearPlaybackProgressBar(
    hasActiveSession: Boolean,
    canSeek: Boolean,
    isPlaying: Boolean,
    isTickerActive: Boolean,
    positionMs: Long,
    positionUpdatedAtElapsedMs: Long,
    playbackSpeed: Float,
    durationMs: Long,
    playedColor: Color,
    trackColor: Color,
    onSeekTo: (Long) -> Unit,
    onSeekingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val isSeekable = hasActiveSession && canSeek && durationMs > 0L

    val onSeekToState = rememberUpdatedState(onSeekTo)
    val onSeekingChangeState = rememberUpdatedState(onSeekingChange)
    val currentPosState = rememberUpdatedState(positionMs)
    val currentPosUpdatedAtState = rememberUpdatedState(positionUpdatedAtElapsedMs)

    var isDragging by remember { mutableStateOf(false) }
    var optimisticAnchor by remember(durationMs, hasActiveSession) {
        mutableStateOf<OptimisticSeekAnchor?>(null)
    }

    LaunchedEffect(positionMs, positionUpdatedAtElapsedMs) {
        val anchor = optimisticAnchor
        if (anchor != null &&
            (positionMs != anchor.originPositionMs || positionUpdatedAtElapsedMs != anchor.originUpdatedAtElapsedMs)
        ) {
            optimisticAnchor = null
        }
    }

    fun computeLivePositionMs(): Long {
        if (!hasActiveSession || durationMs <= 0L) return 0L
        val now = SystemClock.elapsedRealtime()
        val anchor = optimisticAnchor?.takeIf { now - it.setAtElapsedMs <= 1_500L }
        val base = anchor?.targetMs ?: positionMs.coerceAtLeast(0L)
        val updatedAt = anchor?.setAtElapsedMs ?: positionUpdatedAtElapsedMs
        val live = if (isPlaying && playbackSpeed > 0f && updatedAt > 0L) {
            val delta = (now - updatedAt).coerceAtLeast(0L)
            base + (delta * playbackSpeed).toLong()
        } else {
            base
        }
        return live.coerceIn(0L, durationMs)
    }

    val liveFractionState = remember(
        hasActiveSession,
        positionMs,
        positionUpdatedAtElapsedMs,
        isPlaying,
        playbackSpeed,
        durationMs,
    ) {
        mutableFloatStateOf(
            if (durationMs > 0L) {
                (computeLivePositionMs().toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            },
        )
    }
    val elapsedMsState = remember(
        hasActiveSession,
        positionMs,
        positionUpdatedAtElapsedMs,
        durationMs,
    ) {
        mutableLongStateOf(computeLivePositionMs())
    }

    LaunchedEffect(
        hasActiveSession,
        isPlaying,
        isTickerActive,
        isDragging,
        optimisticAnchor,
        positionMs,
        positionUpdatedAtElapsedMs,
        playbackSpeed,
        durationMs,
    ) {
        if (isDragging) return@LaunchedEffect
        val currentMs = computeLivePositionMs()
        liveFractionState.floatValue = if (hasActiveSession && durationMs > 0L) {
            (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        elapsedMsState.longValue = currentMs

        if (!hasActiveSession || !isPlaying || !isTickerActive || durationMs <= 0L) {
            return@LaunchedEffect
        }
        while (true) {
            delay(250L)
            if (isDragging) continue
            val tickMs = computeLivePositionMs()
            liveFractionState.floatValue = (tickMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            if (tickMs / 1_000L != elapsedMsState.longValue / 1_000L) {
                elapsedMsState.longValue = tickMs
            }
        }
    }

    val seekModifier = if (isSeekable) {
        Modifier.pointerInput(durationMs) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                down.consume()

                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                var dragFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
                isDragging = true
                onSeekingChangeState.value(true)
                liveFractionState.floatValue = dragFraction
                elapsedMsState.longValue = (dragFraction * durationMs).roundToLong().coerceIn(0L, durationMs)

                var releasedNormally = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            releasedNormally = true
                            break
                        }
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        liveFractionState.floatValue = dragFraction
                        val previewMs = (dragFraction * durationMs).roundToLong().coerceIn(0L, durationMs)
                        if (previewMs / 1_000L != elapsedMsState.longValue / 1_000L) {
                            elapsedMsState.longValue = previewMs
                        }
                    }

                    if (releasedNormally) {
                        val targetMs = (dragFraction * durationMs).roundToLong().coerceIn(0L, durationMs)
                        liveFractionState.floatValue = dragFraction
                        elapsedMsState.longValue = targetMs
                        optimisticAnchor = OptimisticSeekAnchor(
                            targetMs = targetMs,
                            setAtElapsedMs = SystemClock.elapsedRealtime(),
                            originPositionMs = currentPosState.value,
                            originUpdatedAtElapsedMs = currentPosUpdatedAtState.value,
                        )
                        onSeekToState.value(targetMs)
                    }
                } finally {
                    isDragging = false
                    onSeekingChangeState.value(false)
                }
            }
        }
    } else {
        Modifier
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .then(seekModifier),
        ) {
            val trackHeight = 4.dp.toPx()
            val topY = (size.height - trackHeight) * 0.5f
            val corner = CornerRadius(trackHeight * 0.5f, trackHeight * 0.5f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackHeight),
                cornerRadius = corner,
            )

            val fraction = liveFractionState.floatValue.coerceIn(0f, 1f)
            val fillWidth = (size.width * fraction).coerceIn(0f, size.width)
            if (fillWidth > 0.5f) {
                drawRoundRect(
                    color = playedColor,
                    topLeft = Offset(0f, topY),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = corner,
                )
            }

            if (hasActiveSession && durationMs > 0L) {
                val thumbRadius = if (isDragging) 6.5.dp.toPx() else 4.5.dp.toPx()
                drawCircle(
                    color = playedColor,
                    radius = thumbRadius,
                    center = Offset(
                        fillWidth.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius)),
                        size.height * 0.5f,
                    ),
                )
            }
        }

        if (hasActiveSession && durationMs > 0L) {
            PlaybackTimeRow(
                elapsedMsState = elapsedMsState,
                durationMs = durationMs,
                textColor = palette.textSecondary.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun PlaybackTimeRow(
    elapsedMsState: State<Long>,
    durationMs: Long,
    textColor: Color,
) {
    val totalFormatted = remember(durationMs) { MusicTimeFormatter.formatMillis(durationMs) }
    val elapsedFormatted = MusicTimeFormatter.formatMillis(elapsedMsState.value)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = elapsedFormatted,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
        )
        Text(
            text = totalFormatted,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
        )
    }
}

private const val GIF_PLAYBACK_SPEED_SCALE = 0.65f

/**
 * Draws the cached Bongocat GIF frames in Compose draw phase with zero per-frame recompositions.
 * Freezes cleanly on the current frame when paused and resets to frame 0 when stopped/idle.
 */
@Composable
private fun BongoCatAnimationCanvas(
    shouldAnimate: Boolean,
    hasActiveSession: Boolean,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources
    var animation by remember { mutableStateOf(BongocatGifCache.getCached()) }
    val frameIndexState = remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (animation == null) {
            animation = BongocatGifCache.load(resources, R.raw.bongocat)
        }
    }

    LaunchedEffect(hasActiveSession) {
        if (!hasActiveSession) {
            frameIndexState.intValue = 0
        }
    }

    val loaded = animation
    LaunchedEffect(shouldAnimate, loaded) {
        if (!shouldAnimate || loaded == null || loaded.frames.size <= 1) {
            return@LaunchedEffect
        }
        val frameCount = loaded.frames.size
        while (true) {
            val idx = frameIndexState.intValue.coerceIn(0, frameCount - 1)
            val rawDelayMs = loaded.frameDurationsMs.getOrElse(idx) { 100 }
            val delayMs = (rawDelayMs / GIF_PLAYBACK_SPEED_SCALE).roundToLong().coerceAtLeast(32L)
            delay(delayMs)
            frameIndexState.intValue = (idx + 1) % frameCount
        }
    }

    Canvas(modifier = modifier) {
        val decoded = loaded ?: return@Canvas
        if (decoded.frames.isEmpty()) return@Canvas
        val idx = frameIndexState.intValue.coerceIn(0, decoded.frames.lastIndex)
        val frame = decoded.frames[idx]

        val srcW = decoded.width.toFloat().coerceAtLeast(1f)
        val srcH = decoded.height.toFloat().coerceAtLeast(1f)
        val scale = minOf(size.width / srcW, size.height / srcH)
        val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)
        val offsetX = ((size.width - dstW) * 0.5f).roundToInt()
        val offsetY = ((size.height - dstH) * 0.5f).roundToInt()

        drawImage(
            image = frame,
            dstOffset = IntOffset(offsetX, offsetY),
            dstSize = IntSize(dstW, dstH),
            filterQuality = FilterQuality.Medium,
        )
    }
}

@Composable
private fun MediaAccessPromptContent(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.music_permission_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textPrimary,
        )
        Text(
            text = stringResource(R.string.music_permission_body),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 19.sp,
            ),
            color = palette.textSecondary,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accentPrimary,
                contentColor = palette.inkOnAccent,
            ),
        ) {
            Text(
                text = stringResource(R.string.settings_media_access_button),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}
