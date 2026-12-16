package dev.mlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import dev.mlauncher.data.prefs.LauncherThemeMode
import dev.mlauncher.data.system.WallpaperColorSeed

object MLauncherPalette {
    val AmoledBlack = Color(0xFF000000)
    val DeepNight = Color(0xFF040407)
    val SurfaceCard = Color(0xFF14131E)
    val SurfaceElevated = Color(0xFF1C1B2A)
    val SubtleStroke = Color(0x1EFFFFFF)

    val ClockDigits = Color(0xFFC7CEDF)
    val PastelBlue = Color(0xFF6B8FD4)
    val PastelCoral = Color(0xFFE06B7D)
    val PastelLavender = Color(0xFFA486DB)
    val PastelSage = Color(0xFF8AC48F)
    val PastelOchre = Color(0xFFC7AD6E)

    val BatteryLowTrack = Color(0xFF33151D)
    val BatteryHealthyTrack = Color(0xFF152924)
    val BatteryHealthyFill = Color(0xFF6BC4A6)

    val TextPrimary = Color(0xFFECECF4)
    val TextSecondary = Color(0xFF9898AA)
    val InkDark = Color(0xFF14131E)

    val TextSlotAccents = listOf(
        PastelSage,
        PastelLavender,
        PastelBlue,
        PastelCoral,
        PastelOchre,
    )

    val PetalSlotAccents = listOf(
        PastelBlue,
        PastelCoral,
        PastelOchre,
        PastelSage,
    )
}

@Immutable
data class LauncherThemePalette(
    val mode: LauncherThemeMode,
    val isDark: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val subtleStroke: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val inkOnAccent: Color,
    val drawerScrimColor: Color,
    val textSlotAccents: List<Color>,
    val petalSlotAccents: List<Color>,
    val petalSlotInks: List<Color>,
    val clockDotColors: List<Color>,
    val batteryLowTrack: Color,
    val batteryHealthyTrack: Color,
    val batteryHealthyFill: Color,
    val batteryHealthyInk: Color,
    val batteryLowFill: Color,
    val batteryLowInk: Color,
    val drawerTilePalette: List<Color>,
    val drawerTileInks: List<Color>,
)

object LauncherThemeCatalog {

    private val dynamicCacheLock = Any()
    private var cachedDarkSeed: WallpaperColorSeed? = null
    private var hasCachedDark = false
    private var cachedDarkPalette: LauncherThemePalette? = null
    private var cachedLightSeed: WallpaperColorSeed? = null
    private var hasCachedLight = false
    private var cachedLightPalette: LauncherThemePalette? = null

    fun resolvePalette(
        mode: LauncherThemeMode,
        wallpaperSeed: WallpaperColorSeed?,
    ): LauncherThemePalette = when (mode) {
        LauncherThemeMode.BASE_DARK -> baseDarkPalette()
        LauncherThemeMode.BASE_LIGHT -> baseLightPalette()
        LauncherThemeMode.DARK_COFFEE -> darkCoffeePalette()
        LauncherThemeMode.MONOCHROME -> monochromePalette()
        LauncherThemeMode.DYNAMIC_DARK -> dynamicDarkPalette(wallpaperSeed)
        LauncherThemeMode.DYNAMIC_LIGHT -> dynamicLightPalette(wallpaperSeed)
    }

    fun baseDarkPalette(): LauncherThemePalette = BASE_DARK_PALETTE

    fun baseLightPalette(): LauncherThemePalette = BASE_LIGHT_PALETTE

    fun darkCoffeePalette(): LauncherThemePalette = DARK_COFFEE_PALETTE

    fun monochromePalette(): LauncherThemePalette = MONOCHROME_PALETTE

    fun dynamicDarkPalette(seed: WallpaperColorSeed?): LauncherThemePalette {
        synchronized(dynamicCacheLock) {
            if (hasCachedDark && seed == cachedDarkSeed) {
                cachedDarkPalette?.let { return it }
            }
        }
        val built = buildDynamicDarkPalette(seed)
        synchronized(dynamicCacheLock) {
            cachedDarkSeed = seed
            cachedDarkPalette = built
            hasCachedDark = true
        }
        return built
    }

    fun dynamicLightPalette(seed: WallpaperColorSeed?): LauncherThemePalette {
        synchronized(dynamicCacheLock) {
            if (hasCachedLight && seed == cachedLightSeed) {
                cachedLightPalette?.let { return it }
            }
        }
        val built = buildDynamicLightPalette(seed)
        synchronized(dynamicCacheLock) {
            cachedLightSeed = seed
            cachedLightPalette = built
            hasCachedLight = true
        }
        return built
    }

    private val BASE_DARK_PALETTE = LauncherThemePalette(
        mode = LauncherThemeMode.BASE_DARK,
        isDark = true,
        background = MLauncherPalette.DeepNight,
        surfaceCard = MLauncherPalette.SurfaceCard,
        surfaceElevated = MLauncherPalette.SurfaceElevated,
        subtleStroke = MLauncherPalette.SubtleStroke,
        textPrimary = MLauncherPalette.TextPrimary,
        textSecondary = MLauncherPalette.TextSecondary,
        accentPrimary = MLauncherPalette.PastelLavender,
        accentSecondary = MLauncherPalette.PastelSage,
        accentTertiary = MLauncherPalette.PastelCoral,
        inkOnAccent = MLauncherPalette.InkDark,
        drawerScrimColor = Color(0x94000000),
        textSlotAccents = MLauncherPalette.TextSlotAccents,
        petalSlotAccents = MLauncherPalette.PetalSlotAccents,
        petalSlotInks = List(4) { MLauncherPalette.InkDark },
        clockDotColors = listOf(
            MLauncherPalette.PastelCoral,
            MLauncherPalette.PastelBlue,
            MLauncherPalette.PastelLavender,
        ),
        batteryLowTrack = MLauncherPalette.BatteryLowTrack,
        batteryHealthyTrack = MLauncherPalette.BatteryHealthyTrack,
        batteryHealthyFill = MLauncherPalette.BatteryHealthyFill,
        batteryHealthyInk = MLauncherPalette.InkDark,
        batteryLowFill = MLauncherPalette.PastelCoral,
        batteryLowInk = MLauncherPalette.InkDark,
        drawerTilePalette = listOf(
            Color(0xFF7FA3E0),
            Color(0xFFE47B8C),
            Color(0xFFA98DE0),
            Color(0xFF8CC792),
            Color(0xFFD0B675),
            Color(0xFF7BC4BE),
            Color(0xFFE89F7A),
            Color(0xFFD492C7),
            Color(0xFFA5C47C),
            Color(0xFF82BAE3),
            Color(0xFFE0A899),
            Color(0xFF9EA5E6),
        ),
        drawerTileInks = List(12) { MLauncherPalette.InkDark },
    )

    private val BASE_LIGHT_PALETTE = LauncherThemePalette(
        mode = LauncherThemeMode.BASE_LIGHT,
        isDark = false,
        background = Color(0xFFF4F3F8),
        surfaceCard = Color(0xFFFDFCFE),
        surfaceElevated = Color(0xFFEAE7F3),
        subtleStroke = Color(0x1814131E),
        textPrimary = Color(0xFF171622),
        textSecondary = Color(0xFF605F73),
        accentPrimary = Color(0xFF6D4EC2),
        accentSecondary = Color(0xFF337C49),
        accentTertiary = Color(0xFFC4475D),
        inkOnAccent = Color(0xFF14131E),
        drawerScrimColor = Color(0x4D14131E),
        textSlotAccents = listOf(
            Color(0xFF2E7944),
            Color(0xFF6D4EC2),
            Color(0xFF355EB2),
            Color(0xFFC24358),
            Color(0xFF966E1D),
        ),
        petalSlotAccents = listOf(
            Color(0xFF9AB7EE),
            Color(0xFFF09BA9),
            Color(0xFFE4CD93),
            Color(0xFFA4D8AA),
        ),
        petalSlotInks = List(4) { Color(0xFF14131E) },
        clockDotColors = listOf(
            Color(0xFFE06B7D),
            Color(0xFF6B8FD4),
            Color(0xFFA486DB),
        ),
        batteryLowTrack = Color(0xFFF5DADF),
        batteryHealthyTrack = Color(0xFFDCEEE5),
        batteryHealthyFill = Color(0xFF4CA888),
        batteryHealthyInk = Color(0xFF14131E),
        batteryLowFill = Color(0xFFD04E62),
        batteryLowInk = Color(0xFFFFFFFF),
        drawerTilePalette = listOf(
            Color(0xFF95B4EB),
            Color(0xFFED91A0),
            Color(0xFFB9A1EA),
            Color(0xFF9ED4A4),
            Color(0xFFE0C88B),
            Color(0xFF92D1CC),
            Color(0xFFF0B090),
            Color(0xFFDF9FD4),
            Color(0xFFB6D28F),
            Color(0xFF98C8EB),
            Color(0xFFE8B5A7),
            Color(0xFFAEB4ED),
        ),
        drawerTileInks = List(12) { Color(0xFF14131E) },
    )

    private val DARK_COFFEE_CREAM = Color(0xFFF4E8DC)
    private val DARK_COFFEE_ESPRESSO_INK = Color(0xFF1A100B)

    private val DARK_COFFEE_PETALS = listOf(
        Color(0xFF4E3022), // Dark Chocolate
        Color(0xFF754731), // Roasted Mocha
        Color(0xFF9D6644), // Chestnut
        Color(0xFFC88F5B), // Caramel
    )

    private val DARK_COFFEE_TILES = listOf(
        Color(0xFF3A2319), // Espresso
        Color(0xFF4D2F21), // Dark Chocolate
        Color(0xFF633D2B), // Roasted Mocha
        Color(0xFF7A4C35), // Chestnut
        Color(0xFF915E40), // Toasted Hazelnut
        Color(0xFFAB724B), // Warm Cinnamon
        Color(0xFFC48A5A), // Caramel
        Color(0xFFD4A578), // Crema Latte
    )

    private val DARK_COFFEE_PALETTE = LauncherThemePalette(
        mode = LauncherThemeMode.DARK_COFFEE,
        isDark = true,
        background = Color(0xFF120B08),
        surfaceCard = Color(0xFF1F140F),
        surfaceElevated = Color(0xFF2C1D16),
        subtleStroke = Color(0x28E8CEB4),
        textPrimary = DARK_COFFEE_CREAM,
        textSecondary = Color(0xFFB89E89),
        accentPrimary = Color(0xFFC98F5B),
        accentSecondary = Color(0xFFA87248),
        accentTertiary = Color(0xFFDFB386),
        inkOnAccent = DARK_COFFEE_ESPRESSO_INK,
        drawerScrimColor = Color(0x880B0705),
        textSlotAccents = listOf(
            Color(0xFFDFB386),
            Color(0xFFC98F5B),
            Color(0xFFB57A4F),
            Color(0xFFE8C7A5),
            Color(0xFFA26B46),
        ),
        petalSlotAccents = DARK_COFFEE_PETALS,
        petalSlotInks = DARK_COFFEE_PETALS.map {
            pickContrastInk(it, DARK_COFFEE_ESPRESSO_INK, DARK_COFFEE_CREAM)
        },
        clockDotColors = listOf(
            Color(0xFFDFB386),
            Color(0xFFC98F5B),
            Color(0xFF8D583B),
        ),
        batteryLowTrack = Color(0xFF3A1F16),
        batteryHealthyTrack = Color(0xFF281B14),
        batteryHealthyFill = Color(0xFFC88F5B),
        batteryHealthyInk = DARK_COFFEE_ESPRESSO_INK,
        batteryLowFill = Color(0xFF9A5236),
        batteryLowInk = DARK_COFFEE_CREAM,
        drawerTilePalette = DARK_COFFEE_TILES,
        drawerTileInks = DARK_COFFEE_TILES.map {
            pickContrastInk(it, DARK_COFFEE_ESPRESSO_INK, DARK_COFFEE_CREAM)
        },
    )

    private val MONOCHROME_PALETTE = LauncherThemePalette(
        mode = LauncherThemeMode.MONOCHROME,
        isDark = true,
        background = Color(0xFF000000),
        surfaceCard = Color(0xFF141414),
        surfaceElevated = Color(0xFF222222),
        subtleStroke = Color(0x2BFFFFFF),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFA0A0A0),
        accentPrimary = Color(0xFFEBEBEB),
        accentSecondary = Color(0xFFC6C6C6),
        accentTertiary = Color(0xFF9E9E9E),
        inkOnAccent = Color(0xFF0A0A0A),
        drawerScrimColor = Color(0x88000000),
        textSlotAccents = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE0E0E0),
            Color(0xFFC4C4C4),
            Color(0xFFF0F0F0),
            Color(0xFFB0B0B0),
        ),
        petalSlotAccents = listOf(
            Color(0xFFF0F0F0),
            Color(0xFFC8C8C8),
            Color(0xFFA8A8A8),
            Color(0xFFDCDCDC),
        ),
        petalSlotInks = List(4) { Color(0xFF0A0A0A) },
        clockDotColors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFC8C8C8),
            Color(0xFF909090),
        ),
        batteryLowTrack = Color(0xFF2E2E2E),
        batteryHealthyTrack = Color(0xFF222222),
        batteryHealthyFill = Color(0xFFEAEAEA),
        batteryHealthyInk = Color(0xFF0A0A0A),
        batteryLowFill = Color(0xFFA6A6A6),
        batteryLowInk = Color(0xFF0A0A0A),
        drawerTilePalette = listOf(
            Color(0xFFF2F2F2),
            Color(0xFFD8D8D8),
            Color(0xFFBEBEBE),
            Color(0xFFA4A4A4),
            Color(0xFFE5E5E5),
            Color(0xFFCBCBCB),
            Color(0xFFB1B1B1),
            Color(0xFFECECEC),
        ),
        drawerTileInks = List(8) { Color(0xFF0A0A0A) },
    )

    private fun buildDynamicDarkPalette(seed: WallpaperColorSeed?): LauncherThemePalette {
        if (seed == null) {
            return BASE_DARK_PALETTE.copy(mode = LauncherThemeMode.DYNAMIC_DARK)
        }

        val primaryArgb = seed.primaryArgb
        val fallbackSecondary = shiftTonalArgb(primaryArgb, hueDelta = 42f, targetLightness = 0.56f)
        val fallbackTertiary = shiftTonalArgb(primaryArgb, hueDelta = -42f, targetLightness = 0.56f)
        val primaryHasChroma = hasChroma(primaryArgb, threshold = 0.06f)
        val secondaryArgb = seed.secondaryArgb
            ?.takeIf { !primaryHasChroma || hasChroma(it, threshold = 0.08f) }
            ?: fallbackSecondary
        val tertiaryArgb = seed.tertiaryArgb
            ?.takeIf { !primaryHasChroma || hasChroma(it, threshold = 0.08f) }
            ?: fallbackTertiary

        val darkInk = Color(0xFF101014)
        val lightInk = Color(0xFFF4F4F8)

        // Near-black neutral surfaces with only a subtle whisper of wallpaper tint.
        val bg = Color(ColorUtils.blendARGB(0xFF060609.toInt(), primaryArgb, 0.05f))
        val card = Color(ColorUtils.blendARGB(0xFF111116.toInt(), primaryArgb, 0.06f))
        val elevated = Color(ColorUtils.blendARGB(0xFF1A1A22.toInt(), secondaryArgb, 0.08f))
        val textPrimary = Color(0xFFF2F2F7)
        val textSecondary = Color(ColorUtils.blendARGB(0xFF9A9AA6.toInt(), secondaryArgb, 0.10f))

        // Vibrant wallpaper-derived accent highlights kept sharp against near-black cards.
        val acc1 = ensureReadableAccent(
            toneColor(primaryArgb, minSat = 0.58f, maxSat = 0.90f, targetLightness = 0.66f),
            card,
            isDarkSurface = true,
        )
        val acc2 = ensureReadableAccent(
            toneColor(secondaryArgb, minSat = 0.56f, maxSat = 0.88f, targetLightness = 0.66f),
            card,
            isDarkSurface = true,
        )
        val acc3 = ensureReadableAccent(
            toneColor(tertiaryArgb, minSat = 0.56f, maxSat = 0.88f, targetLightness = 0.64f),
            card,
            isDarkSurface = true,
        )
        val acc4 = ensureReadableAccent(
            toneColor(
                shiftTonalArgb(primaryArgb, hueDelta = 18f, targetLightness = 0.70f),
                minSat = 0.52f,
                maxSat = 0.84f,
                targetLightness = 0.70f,
            ),
            card,
            isDarkSurface = true,
        )
        val acc5 = ensureReadableAccent(
            toneColor(
                shiftTonalArgb(secondaryArgb, hueDelta = -18f, targetLightness = 0.64f),
                minSat = 0.54f,
                maxSat = 0.86f,
                targetLightness = 0.64f,
            ),
            card,
            isDarkSurface = true,
        )

        // Balanced, wallpaper-derived dark tile shades: slightly darker and more muted than Dynamic Light.
        val rawDarkTiles = listOf(
            toneColor(primaryArgb, minSat = 0.38f, maxSat = 0.66f, targetLightness = 0.48f),
            toneColor(secondaryArgb, minSat = 0.38f, maxSat = 0.66f, targetLightness = 0.48f),
            toneColor(tertiaryArgb, minSat = 0.38f, maxSat = 0.66f, targetLightness = 0.48f),
            toneColor(primaryArgb, minSat = 0.36f, maxSat = 0.62f, targetLightness = 0.56f),
            toneColor(primaryArgb, minSat = 0.42f, maxSat = 0.68f, targetLightness = 0.40f),
            toneColor(secondaryArgb, minSat = 0.36f, maxSat = 0.62f, targetLightness = 0.56f),
            toneColor(tertiaryArgb, minSat = 0.36f, maxSat = 0.62f, targetLightness = 0.56f),
            toneColor(
                shiftTonalArgb(secondaryArgb, hueDelta = 26f, targetLightness = 0.47f),
                minSat = 0.38f,
                maxSat = 0.64f,
                targetLightness = 0.47f,
            ),
        )
        val darkTiles = rawDarkTiles.distinct()
        val darkTileInks = darkTiles.map { pickContrastInk(it, darkInk, lightInk) }

        val darkPetals = listOf(
            toneColor(primaryArgb, minSat = 0.38f, maxSat = 0.66f, targetLightness = 0.48f),
            toneColor(secondaryArgb, minSat = 0.38f, maxSat = 0.66f, targetLightness = 0.48f),
            toneColor(tertiaryArgb, minSat = 0.38f, maxSat = 0.66f, targetLightness = 0.48f),
            toneColor(primaryArgb, minSat = 0.36f, maxSat = 0.62f, targetLightness = 0.56f),
        )
        val darkPetalInks = darkPetals.map { pickContrastInk(it, darkInk, lightInk) }

        val batteryFill = toneColor(secondaryArgb, minSat = 0.58f, maxSat = 0.88f, targetLightness = 0.58f)
        val lowFill = ensureReadableAccent(acc3, bg, isDarkSurface = true)

        return LauncherThemePalette(
            mode = LauncherThemeMode.DYNAMIC_DARK,
            isDark = true,
            background = bg,
            surfaceCard = card,
            surfaceElevated = elevated,
            subtleStroke = Color(0x20FFFFFF),
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            accentPrimary = acc1,
            accentSecondary = acc2,
            accentTertiary = acc3,
            inkOnAccent = pickContrastInk(acc1, darkInk, lightInk),
            drawerScrimColor = Color(0x90000000),
            textSlotAccents = listOf(acc1, acc2, acc3, acc4, acc5),
            petalSlotAccents = darkPetals,
            petalSlotInks = darkPetalInks,
            clockDotColors = listOf(acc3, acc1, acc2),
            batteryLowTrack = Color(ColorUtils.blendARGB(0xFF231418.toInt(), tertiaryArgb, 0.14f)),
            batteryHealthyTrack = Color(ColorUtils.blendARGB(0xFF15191C.toInt(), secondaryArgb, 0.14f)),
            batteryHealthyFill = batteryFill,
            batteryHealthyInk = pickContrastInk(batteryFill, darkInk, lightInk),
            batteryLowFill = lowFill,
            batteryLowInk = pickContrastInk(lowFill, darkInk, lightInk),
            drawerTilePalette = darkTiles,
            drawerTileInks = darkTileInks,
        )
    }

    private fun buildDynamicLightPalette(seed: WallpaperColorSeed?): LauncherThemePalette {
        if (seed == null) {
            return BASE_LIGHT_PALETTE.copy(mode = LauncherThemeMode.DYNAMIC_LIGHT)
        }

        val primaryArgb = seed.primaryArgb
        val secondaryArgb = seed.secondaryArgb ?: shiftTonalArgb(primaryArgb, hueDelta = 42f, targetLightness = 0.56f)
        val tertiaryArgb = seed.tertiaryArgb ?: shiftTonalArgb(primaryArgb, hueDelta = -42f, targetLightness = 0.60f)

        val darkInk = Color(0xFF14141C)
        val lightInk = Color(0xFFFFFFFF)

        // Predominantly clean white / near-white surfaces with only a whisper of wallpaper tint.
        val bg = Color(ColorUtils.blendARGB(0xFFF6F6FA.toInt(), primaryArgb, 0.04f))
        val card = Color(ColorUtils.blendARGB(0xFFFFFFFF.toInt(), primaryArgb, 0.03f))
        val elevated = Color(ColorUtils.blendARGB(0xFFECECF2.toInt(), secondaryArgb, 0.06f))
        val textPrimary = Color(0xFF14141B)
        val textSecondary = Color(ColorUtils.blendARGB(0xFF5D5D6A.toInt(), secondaryArgb, 0.10f))

        // Rich, colorful, high-contrast accents for text, selected states & highlights on white surfaces.
        val acc1 = ensureReadableAccent(
            toneColor(primaryArgb, minSat = 0.52f, maxSat = 0.84f, targetLightness = 0.45f),
            card,
            isDarkSurface = false,
        )
        val acc2 = ensureReadableAccent(
            toneColor(secondaryArgb, minSat = 0.50f, maxSat = 0.82f, targetLightness = 0.43f),
            card,
            isDarkSurface = false,
        )
        val acc3 = ensureReadableAccent(
            toneColor(tertiaryArgb, minSat = 0.50f, maxSat = 0.82f, targetLightness = 0.45f),
            card,
            isDarkSurface = false,
        )
        val acc4 = ensureReadableAccent(
            toneColor(
                shiftTonalArgb(primaryArgb, hueDelta = 18f, targetLightness = 0.44f),
                minSat = 0.48f,
                maxSat = 0.78f,
                targetLightness = 0.42f,
            ),
            card,
            isDarkSurface = false,
        )
        val acc5 = ensureReadableAccent(
            toneColor(
                shiftTonalArgb(secondaryArgb, hueDelta = -18f, targetLightness = 0.44f),
                minSat = 0.48f,
                maxSat = 0.78f,
                targetLightness = 0.42f,
            ),
            card,
            isDarkSurface = false,
        )

        // Vibrant, colorful icon tiles extracted from primary, secondary, tertiary & tonal variants.
        val rawLightTiles = listOf(
            toneColor(primaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.60f),
            toneColor(secondaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.60f),
            toneColor(tertiaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.60f),
            toneColor(primaryArgb, minSat = 0.52f, maxSat = 0.80f, targetLightness = 0.68f),
            toneColor(primaryArgb, minSat = 0.58f, maxSat = 0.88f, targetLightness = 0.52f),
            toneColor(secondaryArgb, minSat = 0.52f, maxSat = 0.80f, targetLightness = 0.68f),
            toneColor(tertiaryArgb, minSat = 0.52f, maxSat = 0.80f, targetLightness = 0.68f),
            toneColor(
                shiftTonalArgb(secondaryArgb, hueDelta = 24f, targetLightness = 0.58f),
                minSat = 0.54f,
                maxSat = 0.84f,
                targetLightness = 0.58f,
            ),
        )
        val lightTiles = rawLightTiles.distinct()
        val lightTileInks = lightTiles.map { pickContrastInk(it, darkInk, lightInk) }

        val lightPetals = listOf(
            toneColor(primaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.61f),
            toneColor(secondaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.61f),
            toneColor(tertiaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.61f),
            toneColor(primaryArgb, minSat = 0.52f, maxSat = 0.82f, targetLightness = 0.69f),
        )
        val lightPetalInks = lightPetals.map { pickContrastInk(it, darkInk, lightInk) }

        val batteryFill = toneColor(secondaryArgb, minSat = 0.54f, maxSat = 0.84f, targetLightness = 0.56f)
        val lowFill = toneColor(tertiaryArgb, minSat = 0.56f, maxSat = 0.86f, targetLightness = 0.54f)

        return LauncherThemePalette(
            mode = LauncherThemeMode.DYNAMIC_LIGHT,
            isDark = false,
            background = bg,
            surfaceCard = card,
            surfaceElevated = elevated,
            subtleStroke = Color(0x1614131E),
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            accentPrimary = acc1,
            accentSecondary = acc2,
            accentTertiary = acc3,
            inkOnAccent = pickContrastInk(acc1, darkInk, lightInk),
            drawerScrimColor = Color(0x4D14131E),
            textSlotAccents = listOf(acc1, acc2, acc3, acc4, acc5),
            petalSlotAccents = lightPetals,
            petalSlotInks = lightPetalInks,
            clockDotColors = listOf(lightPetals[2], lightPetals[0], lightPetals[1]),
            batteryLowTrack = Color(ColorUtils.blendARGB(0xFFF5E1E5.toInt(), tertiaryArgb, 0.12f)),
            batteryHealthyTrack = Color(ColorUtils.blendARGB(0xFFE4ECE8.toInt(), secondaryArgb, 0.14f)),
            batteryHealthyFill = batteryFill,
            batteryHealthyInk = pickContrastInk(batteryFill, darkInk, lightInk),
            batteryLowFill = lowFill,
            batteryLowInk = pickContrastInk(lowFill, darkInk, lightInk),
            drawerTilePalette = lightTiles,
            drawerTileInks = lightTileInks,
        )
    }

    private fun hasChroma(argb: Int, threshold: Float): Boolean {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        return hsl[1] > threshold
    }

    private fun shiftTonalArgb(argb: Int, hueDelta: Float, targetLightness: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[0] = ((hsl[0] + hueDelta) % 360f + 360f) % 360f
        hsl[2] = targetLightness.coerceIn(0.18f, 0.84f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun toneColor(
        argb: Int,
        minSat: Float,
        maxSat: Float,
        targetLightness: Float,
    ): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        // Preserve grayscale wallpapers cleanly instead of artificially injecting saturation.
        if (hsl[1] > 0.04f) {
            hsl[1] = hsl[1].coerceIn(minSat, maxSat)
        }
        hsl[2] = targetLightness.coerceIn(0.14f, 0.88f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun ensureReadableAccent(
        accent: Color,
        surface: Color,
        isDarkSurface: Boolean,
        minContrast: Double = 4.2,
    ): Color {
        val surfaceArgb = surface.toArgb()
        var currentArgb = accent.toArgb()
        if (ColorUtils.calculateContrast(currentArgb, surfaceArgb) >= minContrast) {
            return Color(currentArgb)
        }
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(currentArgb, hsl)
        val step = if (isDarkSurface) 0.06f else -0.06f
        for (i in 0 until 12) {
            hsl[2] = (hsl[2] + step).coerceIn(0.16f, 0.90f)
            currentArgb = ColorUtils.HSLToColor(hsl)
            if (ColorUtils.calculateContrast(currentArgb, surfaceArgb) >= minContrast) {
                return Color(currentArgb)
            }
        }
        return Color(currentArgb)
    }

    private fun pickContrastInk(background: Color, darkInk: Color, lightInk: Color): Color {
        val bgArgb = background.toArgb()
        val darkContrast = ColorUtils.calculateContrast(darkInk.toArgb(), bgArgb)
        val lightContrast = ColorUtils.calculateContrast(lightInk.toArgb(), bgArgb)
        return if (darkContrast >= lightContrast) darkInk else lightInk
    }
}

val LocalMLauncherPalette = staticCompositionLocalOf { LauncherThemeCatalog.baseDarkPalette() }

object MLauncherThemeTokens {
    val palette: LauncherThemePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalMLauncherPalette.current
}

private val MLauncherTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun MLauncherTheme(
    palette: LauncherThemePalette = LauncherThemeCatalog.baseDarkPalette(),
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accentPrimary,
                onPrimary = palette.inkOnAccent,
                secondary = palette.accentSecondary,
                onSecondary = palette.inkOnAccent,
                tertiary = palette.accentTertiary,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surfaceCard,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.subtleStroke,
            )
        } else {
            lightColorScheme(
                primary = palette.accentPrimary,
                onPrimary = Color.White,
                secondary = palette.accentSecondary,
                onSecondary = Color.White,
                tertiary = palette.accentTertiary,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surfaceCard,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.subtleStroke,
            )
        }
    }

    CompositionLocalProvider(LocalMLauncherPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MLauncherTypography,
            content = content,
        )
    }
}
