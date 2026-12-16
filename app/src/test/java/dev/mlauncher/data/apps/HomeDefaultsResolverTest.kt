package dev.mlauncher.data.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDefaultsResolverTest {

    private data class FakeApp(
        override val label: String,
        override val packageName: String,
        override val stableKey: String = "$packageName/.Main@0",
    ) : LaunchableApp

    @Test
    fun `toMonogram derives expected two-letter codes`() {
        assertEquals("GM", HomeDefaultsResolver.toMonogram("Google Maps"))
        assertEquals("YT", HomeDefaultsResolver.toMonogram("YouTube"))
        assertEquals("DC", HomeDefaultsResolver.toMonogram("Discord"))
        assertEquals("FI", HomeDefaultsResolver.toMonogram("Files"))
        assertEquals("XX", HomeDefaultsResolver.toMonogram("X"))
    }

    @Test
    fun `seedFromInstalled populates textList and petals with distinct apps when available`() {
        val installed = listOf(
            FakeApp("Spotify", "com.spotify.music"),
            FakeApp("Files", "com.google.android.apps.nbu.files"),
            FakeApp("Photos", "com.google.android.apps.photos"),
            FakeApp("Pinterest", "com.pinterest"),
            FakeApp("Gmail", "com.google.android.gm"),
            FakeApp("Discord", "com.discord"),
            FakeApp("YouTube", "com.google.android.youtube"),
            FakeApp("Google", "com.google.android.googlequicksearchbox"),
            FakeApp("Maps", "com.google.android.apps.maps"),
        )

        val seeded = HomeDefaultsResolver.seedFromInstalled(installed)
        assertEquals(5, seeded.textListKeys.size)
        assertEquals(4, seeded.petalKeys.size)

        val combined = seeded.textListKeys + seeded.petalKeys
        assertEquals(9, combined.toSet().size)
        assertTrue(seeded.petalKeys.contains("com.discord/.Main@0"))
        assertTrue(seeded.petalKeys.contains("com.google.android.youtube/.Main@0"))
    }
}
