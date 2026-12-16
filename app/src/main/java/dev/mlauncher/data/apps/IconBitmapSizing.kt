package dev.mlauncher.data.apps

/**
 * Pure sizing math for downscaling bitmaps without stretching aspect ratio.
 */
object IconBitmapSizing {
    fun computeBoundedSize(
        intrinsicWidth: Int,
        intrinsicHeight: Int,
        maxSizePx: Int,
    ): Pair<Int, Int> {
        val safeMax = maxSizePx.coerceAtLeast(1)
        val w = if (intrinsicWidth > 0) intrinsicWidth else safeMax
        val h = if (intrinsicHeight > 0) intrinsicHeight else safeMax
        val maxDim = maxOf(w, h)
        if (maxDim <= safeMax) return w to h

        val scale = safeMax.toFloat() / maxDim.toFloat()
        return (w * scale).toInt().coerceAtLeast(1) to (h * scale).toInt().coerceAtLeast(1)
    }
}
