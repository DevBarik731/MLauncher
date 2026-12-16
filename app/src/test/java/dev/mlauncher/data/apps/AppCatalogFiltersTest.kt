package dev.mlauncher.data.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCatalogFiltersTest {

    private data class FakeApp(
        override val label: String,
        override val packageName: String,
        override val stableKey: String,
    ) : LaunchableApp

    private val sampleApps = listOf(
        FakeApp("Zebra Notes", "com.example.notes", "com.example.notes/.Main@0"),
        FakeApp("Aurora Music", "com.example.music", "com.example.music/.Player@0"),
        FakeApp("Camera", "com.android.camera", "com.android.camera/.Cam@0"),
    )

    @Test
    fun `filterAndSort sorts alphabetically when query is blank`() {
        val result = AppCatalogFilters.filterAndSort(sampleApps, "   ")
        assertEquals(listOf("Aurora Music", "Camera", "Zebra Notes"), result.map { it.label })
    }

    @Test
    fun `filterAndSort matches label and package name case-insensitively`() {
        assertEquals(
            listOf("Aurora Music"),
            AppCatalogFilters.filterAndSort(sampleApps, "aurora").map { it.label },
        )
        assertEquals(
            listOf("Zebra Notes"),
            AppCatalogFilters.filterAndSort(sampleApps, "example.notes").map { it.label },
        )
    }

    @Test
    fun `resolvePinnedApps preserves order and skips uninstalled keys`() {
        val pinned = AppCatalogFilters.resolvePinnedApps(
            apps = sampleApps,
            pinnedKeys = listOf(
                "com.example.notes/.Main@0",
                "com.missing.app/.Main@0",
                "com.android.camera/.Cam@0",
            ),
        )
        assertEquals(listOf("Zebra Notes", "Camera"), pinned.map { it.label })
    }
}
