package dev.mlauncher.ui.home.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.mlauncher.data.apps.AppInfo
import dev.mlauncher.ui.theme.MLauncherPalette

@Immutable
data class DrawerAppItem(
    val app: AppInfo,
    val initial: String,
    val tileColor: Color,
    val colorIndex: Int = 0,
)

/**
 * Deterministic pastel styling and initial-letter formatting for app drawer tiles.
 */
object DrawerTypographicStyle {

    val PastelTileColors: List<Color> = listOf(
        Color(0xFF7FA3E0), // Pastel Blue
        Color(0xFFE47B8C), // Pastel Coral
        Color(0xFFA98DE0), // Pastel Lavender
        Color(0xFF8CC792), // Pastel Sage
        Color(0xFFD0B675), // Pastel Ochre
        Color(0xFF7BC4BE), // Pastel Teal
        Color(0xFFE89F7A), // Pastel Peach
        Color(0xFFD492C7), // Pastel Mauve
        Color(0xFFA5C47C), // Pastel Olive-Mint
        Color(0xFF82BAE3), // Pastel Sky
        Color(0xFFE0A899), // Pastel Terracotta
        Color(0xFF9EA5E6), // Pastel Indigo
    )

    val ForegroundInk: Color = MLauncherPalette.InkDark

    fun initialLetter(label: String): String {
        val first = label.trim().firstOrNull() ?: return "?"
        return first.uppercaseChar().toString()
    }

    /**
     * Computes a deterministic FNV-1a hash index from [packageName] so apps keep
     * stable pastel colors across launches while distinguishing identical initials.
     */
    fun colorIndexForPackage(
        packageName: String,
        paletteSize: Int = PastelTileColors.size,
    ): Int {
        if (paletteSize <= 0) return 0
        var hash = 0x811c9dc5.toInt()
        for (ch in packageName) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return (hash and 0x7fffffff) % paletteSize
    }

    fun colorForPackage(packageName: String): Color {
        return PastelTileColors[colorIndexForPackage(packageName)]
    }

    fun toDrawerItem(app: AppInfo): DrawerAppItem {
        val index = colorIndexForPackage(app.packageName)
        return DrawerAppItem(
            app = app,
            initial = initialLetter(app.label),
            tileColor = PastelTileColors[index],
            colorIndex = index,
        )
    }
}
