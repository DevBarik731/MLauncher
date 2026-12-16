package dev.mlauncher.ui.home.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.text.format.DateFormat
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.mlauncher.R
import dev.mlauncher.data.prefs.HeroArtworkPreset
import dev.mlauncher.data.system.HomeDateFormatter
import dev.mlauncher.ui.theme.LocalMLauncherPalette
import dev.mlauncher.ui.theme.MLauncherPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@DrawableRes
private fun presetDrawableRes(preset: HeroArtworkPreset): Int? = when (preset) {
    HeroArtworkPreset.MINIMAL_DUSK -> null
    HeroArtworkPreset.BALCONY -> R.drawable.artwork_balcony
    HeroArtworkPreset.DUSK_WALK -> R.drawable.artwork_dusk_walk
    HeroArtworkPreset.HORIZON -> R.drawable.artwork_horizon
    HeroArtworkPreset.CIRCUIT -> R.drawable.artwork_circuit
    HeroArtworkPreset.MEADOW -> R.drawable.artwork_meadow
    HeroArtworkPreset.SKY_BLOSSOM -> R.drawable.artwork_sky_blossom
    HeroArtworkPreset.SUNFLOWER_HALO -> R.drawable.artwork_sunflower_halo
    HeroArtworkPreset.PETALS_BREEZE -> R.drawable.artwork_petals_breeze
    HeroArtworkPreset.OCEAN_SUNLIGHT -> R.drawable.artwork_ocean_sunlight
    HeroArtworkPreset.CRIMSON_GIFT -> R.drawable.artwork_crimson_gift
    HeroArtworkPreset.EVENING_BRIDGE -> R.drawable.artwork_evening_bridge
    HeroArtworkPreset.SHRINE_PEAK -> R.drawable.artwork_shrine_peak
    HeroArtworkPreset.BUS_STOP -> R.drawable.artwork_bus_stop
    HeroArtworkPreset.AMBER_GAZE -> R.drawable.artwork_amber_gaze
    HeroArtworkPreset.NEON_CITY -> R.drawable.artwork_neon_city
}

private object HeroArtworkBitmapCache {
    private data class BlurredKey(
        @DrawableRes val resId: Int,
        val radiusDp: Int,
    )

    private val cache = LruCache<Int, ImageBitmap>(8)
    private val blurredCache = LruCache<BlurredKey, ImageBitmap>(6)

    fun getCached(@DrawableRes resId: Int): ImageBitmap? = cache.get(resId)

    fun getCachedBlurred(@DrawableRes resId: Int, radiusDp: Int): ImageBitmap? {
        if (radiusDp <= 0) return cache.get(resId)
        return blurredCache.get(BlurredKey(resId, radiusDp))
    }

    suspend fun load(resources: Resources, @DrawableRes resId: Int): ImageBitmap? {
        cache.get(resId)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(resId)?.let { return@withContext it }
            val bitmap = decodeSampled(resources, resId) ?: return@withContext null
            cache.put(resId, bitmap)
            bitmap
        }
    }

    suspend fun loadBlurred(resources: Resources, @DrawableRes resId: Int, radiusDp: Int): ImageBitmap? {
        if (radiusDp <= 0) return load(resources, resId)
        val key = BlurredKey(resId, radiusDp)
        blurredCache.get(key)?.let { return it }
        val base = load(resources, resId) ?: return null
        return withContext(Dispatchers.Default) {
            blurredCache.get(key)?.let { return@withContext it }
            val blurred = blurScaledBitmap(base, radiusDp)
            blurredCache.put(key, blurred)
            blurred
        }
    }

    private fun blurScaledBitmap(source: ImageBitmap, radiusDp: Int): ImageBitmap {
        val srcBitmap = source.asAndroidBitmap()
        val downW = (srcBitmap.width / 4).coerceAtLeast(64)
        val downH = (srcBitmap.height / 4).coerceAtLeast(64)
        val scaled = Bitmap.createScaledBitmap(srcBitmap, downW, downH, true)

        val radiusPx = (radiusDp * 0.25f * 0.75f).roundToInt().coerceIn(1, 24)
        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        val scratch = IntArray(w * h)
        repeat(2) {
            boxBlurPass(pixels, scratch, w, h, radiusPx, horizontal = true)
            boxBlurPass(scratch, pixels, w, h, radiusPx, horizontal = false)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== srcBitmap) scaled.recycle()
        out.prepareToDraw()
        return out.asImageBitmap()
    }

    private fun boxBlurPass(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        radius: Int,
        horizontal: Boolean,
    ) {
        val span = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until h) {
                val rowOffset = y * w
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (dx in -radius..radius) {
                    val c = src[rowOffset + dx.coerceIn(0, w - 1)]
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until w) {
                    dst[rowOffset + x] = (0xFF shl 24) or
                        ((rSum / span) shl 16) or
                        ((gSum / span) shl 8) or
                        (bSum / span)
                    val outIdx = rowOffset + (x - radius).coerceIn(0, w - 1)
                    val inIdx = rowOffset + (x + radius + 1).coerceIn(0, w - 1)
                    val outC = src[outIdx]
                    val inC = src[inIdx]
                    rSum += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                    gSum += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                    bSum += (inC and 0xFF) - (outC and 0xFF)
                }
            }
        } else {
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (dy in -radius..radius) {
                    val c = src[dy.coerceIn(0, h - 1) * w + x]
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until h) {
                    dst[y * w + x] = (0xFF shl 24) or
                        ((rSum / span) shl 16) or
                        ((gSum / span) shl 8) or
                        (bSum / span)
                    val outIdx = (y - radius).coerceIn(0, h - 1) * w + x
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1) * w + x
                    val outC = src[outIdx]
                    val inC = src[inIdx]
                    rSum += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                    gSum += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                    bSum += (inC and 0xFF) - (outC and 0xFF)
                }
            }
        }
    }

    private fun decodeSampled(resources: Resources, @DrawableRes resId: Int): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, resId, bounds)

        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= 720) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeResource(resources, resId, decodeOpts)
            ?: return null
        decoded.prepareToDraw()
        return decoded.asImageBitmap()
    }
}

/**
 * Top rounded hero artwork card that smoothly toggles on tap between the Day/Date view
 * and a digital clock view without changing artwork or card layout.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeroArtworkCard(
    artworkPreset: HeroArtworkPreset,
    showClockView: Boolean,
    artworkBlurDp: Float = 0f,
    onToggleMode: () -> Unit,
    onSelectArtworkPreset: (HeroArtworkPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
                .combinedClickable(
                    onClick = onToggleMode,
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            HeroArtworkBackdrop(
                preset = artworkPreset,
                artworkBlurDp = artworkBlurDp,
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x5508080E)),
            )

            AnimatedContent(
                targetState = showClockView,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "hero_card_clock_toggle",
                modifier = Modifier.fillMaxSize(),
            ) { clockActive ->
                if (clockActive) {
                    ClockArtworkOverlay()
                } else {
                    DateArtworkOverlay()
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.toggle_clock_view)) },
                onClick = {
                    menuExpanded = false
                    onToggleMode()
                },
            )
            HorizontalDivider()
            HeroArtworkPreset.entries.forEach { preset ->
                val selectedPrefix = if (preset == artworkPreset) "● " else "   "
                DropdownMenuItem(
                    text = { Text(text = "$selectedPrefix${preset.displayName}") },
                    onClick = {
                        menuExpanded = false
                        onSelectArtworkPreset(preset)
                    },
                )
            }
        }
    }
}

@Composable
private fun DateArtworkOverlay() {
    val localDate = rememberCurrentLocalDate()
    val (weekday, formattedDate) = remember(localDate) {
        HomeDateFormatter.formatHeroDate(localDate)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = weekday,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MLauncherPalette.TextPrimary,
            )
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = MLauncherPalette.TextPrimary.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun ClockArtworkOverlay() {
    val context = LocalContext.current
    val nowMillis = rememberCurrentMinuteTimeMillis()
    val is24Hour = DateFormat.is24HourFormat(context)

    val zonedDateTime = remember(nowMillis) {
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
    }
    val hourValue = remember(zonedDateTime, is24Hour) {
        if (is24Hour) {
            zonedDateTime.hour
        } else {
            val h = zonedDateTime.hour % 12
            if (h == 0) 12 else h
        }
    }
    val hourText = remember(hourValue) { String.format(Locale.US, "%02d", hourValue) }
    val minuteText = remember(zonedDateTime.minute) {
        String.format(Locale.US, "%02d", zonedDateTime.minute)
    }
    val (weekday, formattedDate) = remember(zonedDateTime.toLocalDate()) {
        HomeDateFormatter.formatHeroDate(zonedDateTime.toLocalDate())
    }
    val periodSuffix = if (!is24Hour) {
        if (zonedDateTime.hour < 12) "am" else "pm"
    } else {
        null
    }
    val digitShadow = remember {
        Shadow(
            color = Color(0x66000000),
            offset = Offset(0f, 2f),
            blurRadius = 8f,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = hourText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 62.sp,
                        lineHeight = 66.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.5).sp,
                        fontFeatureSettings = "tnum",
                        shadow = digitShadow,
                    ),
                    color = MLauncherPalette.TextPrimary,
                    maxLines = 1,
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val dots = LocalMLauncherPalette.current.clockDotColors
                    ClockColonDot(color = dots[0])
                    ClockColonDot(color = dots[1])
                    ClockColonDot(color = dots[2])
                }

                Text(
                    text = minuteText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 62.sp,
                        lineHeight = 66.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.5).sp,
                        fontFeatureSettings = "tnum",
                        shadow = digitShadow,
                    ),
                    color = MLauncherPalette.TextPrimary,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val secondaryDateText = if (periodSuffix != null) {
                "$periodSuffix · $weekday · $formattedDate"
            } else {
                "$weekday · $formattedDate"
            }
            Text(
                text = secondaryDateText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    shadow = digitShadow,
                ),
                color = MLauncherPalette.TextPrimary.copy(alpha = 0.88f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ClockColonDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun HeroArtworkBackdrop(
    preset: HeroArtworkPreset,
    artworkBlurDp: Float,
) {
    val resources = LocalContext.current.resources
    val clampedBlurDp = artworkBlurDp.coerceIn(0f, 30f)
    val effectiveBlurDp = clampedBlurDp * 0.25f
    val useGpuBlur = effectiveBlurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useCpuBlurFallback = effectiveBlurDp > 0f && Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    val blurRadiusInt = clampedBlurDp.roundToInt()
    val backdropModifier = if (useGpuBlur) {
        Modifier
            .fillMaxSize()
            .blur(radius = effectiveBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = backdropModifier) {
        Crossfade(
            targetState = preset,
            animationSpec = tween(durationMillis = 160),
            label = "hero_artwork_preset",
        ) { targetPreset ->
            val drawableRes = presetDrawableRes(targetPreset)
            if (drawableRes == null) {
                MinimalDuskArtwork()
            } else if (useCpuBlurFallback) {
                var blurredBitmap by remember(drawableRes, blurRadiusInt) {
                    mutableStateOf(HeroArtworkBitmapCache.getCachedBlurred(drawableRes, blurRadiusInt))
                }
                LaunchedEffect(drawableRes, blurRadiusInt) {
                    if (blurredBitmap == null) {
                        blurredBitmap = HeroArtworkBitmapCache.loadBlurred(resources, drawableRes, blurRadiusInt)
                    }
                }
                val loaded = blurredBitmap ?: HeroArtworkBitmapCache.getCached(drawableRes)
                if (loaded != null) {
                    Image(
                        bitmap = loaded,
                        contentDescription = targetPreset.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    MinimalDuskArtwork()
                }
            } else {
                // Read synchronously from cache when drawableRes changes so cached switches start on frame 0.
                var decodedBitmap by remember(drawableRes) {
                    mutableStateOf(HeroArtworkBitmapCache.getCached(drawableRes))
                }
                LaunchedEffect(drawableRes) {
                    if (decodedBitmap == null) {
                        decodedBitmap = HeroArtworkBitmapCache.load(resources, drawableRes)
                    }
                }

                val loaded = decodedBitmap
                if (loaded != null) {
                    Image(
                        bitmap = loaded,
                        contentDescription = targetPreset.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    MinimalDuskArtwork()
                }
            }
        }
    }
}

/**
 * Default minimalist abstract dusk canvas (non-anime default aesthetic) with cached geometry.
 */
@Composable
private fun MinimalDuskArtwork() {
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val skyBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1D243B),
                        Color(0xFF2F2640),
                        Color(0xFF472B3B),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                val glowCenter = Offset(size.width * 0.78f, size.height * 0.28f)
                val glowRadius = size.width * 0.45f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        MLauncherPalette.PastelCoral.copy(alpha = 0.34f),
                        Color.Transparent,
                    ),
                    center = glowCenter,
                    radius = glowRadius,
                )
                val ridgeOne = Path().apply {
                    moveTo(0f, size.height * 0.72f)
                    cubicTo(
                        size.width * 0.30f,
                        size.height * 0.56f,
                        size.width * 0.65f,
                        size.height * 0.84f,
                        size.width,
                        size.height * 0.62f,
                    )
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                val ridgeTwo = Path().apply {
                    moveTo(0f, size.height * 0.86f)
                    cubicTo(
                        size.width * 0.42f,
                        size.height * 0.70f,
                        size.width * 0.72f,
                        size.height * 0.92f,
                        size.width,
                        size.height * 0.78f,
                    )
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                val ridgeOneColor = Color(0xFF181826).copy(alpha = 0.78f)
                val ridgeTwoColor = Color(0xFF11101A).copy(alpha = 0.92f)

                onDrawBehind {
                    drawRect(brush = skyBrush)
                    drawCircle(brush = glowBrush, radius = glowRadius, center = glowCenter)
                    drawPath(ridgeOne, color = ridgeOneColor)
                    drawPath(ridgeTwo, color = ridgeTwoColor)
                }
            },
    )
}

@Composable
private fun rememberCurrentLocalDate(): LocalDate {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentDate by remember { mutableStateOf(LocalDate.now()) }

    DisposableEffect(context, lifecycleOwner) {
        fun refreshDate() {
            val today = LocalDate.now()
            if (today != currentDate) {
                currentDate = today
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) = refreshDate()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshDate()
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        refreshDate()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            context.unregisterReceiver(receiver)
        }
    }

    return currentDate
}

@Composable
private fun rememberCurrentMinuteTimeMillis(): Long {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(context, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                currentMillis = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        currentMillis = System.currentTimeMillis()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            context.unregisterReceiver(receiver)
        }
    }

    return currentMillis
}
