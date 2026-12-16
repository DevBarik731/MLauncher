package dev.mlauncher.data.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class IconBitmapSizingTest {

    @Test
    fun `computeBoundedSize preserves dimensions when already within bound`() {
        assertEquals(96 to 96, IconBitmapSizing.computeBoundedSize(96, 96, 144))
        assertEquals(144 to 120, IconBitmapSizing.computeBoundedSize(144, 120, 144))
    }

    @Test
    fun `computeBoundedSize downscales oversized icons preserving aspect ratio`() {
        assertEquals(144 to 144, IconBitmapSizing.computeBoundedSize(432, 432, 144))
        assertEquals(144 to 72, IconBitmapSizing.computeBoundedSize(400, 200, 144))
    }

    @Test
    fun `computeBoundedSize falls back to maxSizePx for non-positive intrinsic bounds`() {
        assertEquals(144 to 144, IconBitmapSizing.computeBoundedSize(-1, -1, 144))
    }
}
