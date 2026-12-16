package dev.mlauncher.ui.home.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerSettleMathTest {

    @Test
    fun `upward fling settles open regardless of small progress`() {
        assertTrue(
            DrawerSettleMath.shouldSettleOpen(
                progress = 0.05f,
                velocityY = -420f,
                wasOpen = false,
            ),
        )
    }

    @Test
    fun `short deliberate upward drag settles open without exaggerated movement`() {
        assertTrue(
            DrawerSettleMath.shouldSettleOpen(
                progress = 0.15f,
                velocityY = 0f,
                wasOpen = false,
            ),
        )
        assertFalse(
            DrawerSettleMath.shouldSettleOpen(
                progress = 0.10f,
                velocityY = 0f,
                wasOpen = false,
            ),
        )
    }

    @Test
    fun `downward fling settles closed even when mostly open`() {
        assertFalse(
            DrawerSettleMath.shouldSettleOpen(
                progress = 0.90f,
                velocityY = 450f,
                wasOpen = true,
            ),
        )
    }

    @Test
    fun `slow drag when open requires meaningful downward pull to close`() {
        assertFalse(DrawerSettleMath.shouldSettleOpen(progress = 0.72f, velocityY = 0f, wasOpen = true))
        assertTrue(DrawerSettleMath.shouldSettleOpen(progress = 0.82f, velocityY = 0f, wasOpen = true))
    }

    @Test
    fun `decideBackAction prioritizes keyboard dismissal then drawer close then none`() {
        assertEquals(
            DrawerSettleMath.BackAction.DISMISS_KEYBOARD,
            DrawerSettleMath.decideBackAction(isKeyboardVisible = true, isDrawerOpenOrActive = true),
        )
        assertEquals(
            DrawerSettleMath.BackAction.CLOSE_DRAWER,
            DrawerSettleMath.decideBackAction(isKeyboardVisible = false, isDrawerOpenOrActive = true),
        )
        assertEquals(
            DrawerSettleMath.BackAction.NONE,
            DrawerSettleMath.decideBackAction(isKeyboardVisible = false, isDrawerOpenOrActive = false),
        )
    }

    @Test
    fun `nested scroll consumes only exact offset delta needed and leaves remainder for grid`() {
        // Drawer is at 4px from open, user scrolls up by -20px: only -4px should be consumed.
        val consumed = DrawerNestedScrollMath.computePreScrollConsumedY(
            dy = -20f,
            offsetPx = 4f,
            closedOffsetPx = 1000f,
            isGridAtTop = true,
            isOpeningAnimation = false,
        )
        assertEquals(-4f, consumed, 0.001f)
    }

    @Test
    fun `nested scroll does not intercept grid scroll during opening animation`() {
        val consumed = DrawerNestedScrollMath.computePreScrollConsumedY(
            dy = -30f,
            offsetPx = 40f,
            closedOffsetPx = 1000f,
            isGridAtTop = true,
            isOpeningAnimation = true,
        )
        assertEquals(0f, consumed, 0.001f)
    }

    @Test
    fun `nested scroll intercepts downward pull only when grid is at top`() {
        assertEquals(
            0f,
            DrawerNestedScrollMath.computePreScrollConsumedY(
                dy = 25f,
                offsetPx = 0f,
                closedOffsetPx = 1000f,
                isGridAtTop = false,
                isOpeningAnimation = false,
            ),
            0.001f,
        )
        assertEquals(
            25f,
            DrawerNestedScrollMath.computePreScrollConsumedY(
                dy = 25f,
                offsetPx = 0f,
                closedOffsetPx = 1000f,
                isGridAtTop = true,
                isOpeningAnimation = false,
            ),
            0.001f,
        )
    }

    @Test
    fun `preFling never swallows grid flings when drawer is open at rest or still opening`() {
        assertFalse(
            DrawerNestedScrollMath.shouldConsumePreFling(
                offsetPx = 0f,
                isDragging = true,
                isOpeningAnimation = false,
            ),
        )
        assertFalse(
            DrawerNestedScrollMath.shouldConsumePreFling(
                offsetPx = 30f,
                isDragging = false,
                isOpeningAnimation = true,
            ),
        )
        assertTrue(
            DrawerNestedScrollMath.shouldConsumePreFling(
                offsetPx = 60f,
                isDragging = true,
                isOpeningAnimation = false,
            ),
        )
    }
}
