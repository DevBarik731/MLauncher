package dev.mlauncher.ui.home.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerTypographicStyleTest {

    @Test
    fun `initialLetter returns uppercase first character with safe fallback`() {
        assertEquals("S", DrawerTypographicStyle.initialLetter("spotify"))
        assertEquals("C", DrawerTypographicStyle.initialLetter("  chrome"))
        assertEquals("?", DrawerTypographicStyle.initialLetter("   "))
    }

    @Test
    fun `colorIndexForPackage is deterministic and bounded`() {
        val pkg = "com.google.android.youtube"
        val first = DrawerTypographicStyle.colorIndexForPackage(pkg)
        val second = DrawerTypographicStyle.colorIndexForPackage(pkg)

        assertEquals(first, second)
        assertTrue(first in DrawerTypographicStyle.PastelTileColors.indices)
    }

    @Test
    fun `colorForPackage distinguishes apps with identical initials`() {
        val spotifyColor = DrawerTypographicStyle.colorForPackage("com.spotify.music")
        val settingsColor = DrawerTypographicStyle.colorForPackage("com.android.settings")
        assertNotEquals(spotifyColor, settingsColor)
    }
}
