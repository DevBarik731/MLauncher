package dev.mlauncher.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedAppsCodecTest {

    @Test
    fun `encode and decode preserve order and deduplicate`() {
        val raw = PinnedAppsCodec.encode(listOf("pkg.a/Main@0", "pkg.b/Main@0", "pkg.a/Main@0"))
        assertEquals(
            listOf("pkg.a/Main@0", "pkg.b/Main@0"),
            PinnedAppsCodec.decode(raw),
        )
    }

    @Test
    fun `togglePin adds and removes keys while respecting maxPinned`() {
        val afterAdd = PinnedAppsCodec.togglePin(listOf("a", "b"), "c", maxPinned = 3)
        assertEquals(listOf("a", "b", "c"), afterAdd)

        val afterOverflow = PinnedAppsCodec.togglePin(afterAdd, "d", maxPinned = 3)
        assertEquals(listOf("b", "c", "d"), afterOverflow)

        val afterRemove = PinnedAppsCodec.togglePin(afterOverflow, "c", maxPinned = 3)
        assertEquals(listOf("b", "d"), afterRemove)
    }

    @Test
    fun `replaceAt updates slot and swaps existing items`() {
        val initial = listOf("a", "b", "c", "d")
        assertEquals(
            listOf("a", "x", "c", "d"),
            PinnedAppsCodec.replaceAt(initial, index = 1, newKey = "x", maxSize = 4),
        )
        assertEquals(
            listOf("c", "b", "a", "d"),
            PinnedAppsCodec.replaceAt(initial, index = 0, newKey = "c", maxSize = 4),
        )
    }
}
