package com.soh3il.calendar.widget

import kotlin.math.sqrt

/** Prevents full-screen/foldable widgets from allocating oversized ARGB bitmaps. */
internal const val MAX_WIDGET_BITMAP_PIXELS = 3_000_000

internal fun boundedBitmapSize(
    widthPx: Int,
    heightPx: Int,
    maxPixels: Int = MAX_WIDGET_BITMAP_PIXELS
): Pair<Int, Int> {
    if (widthPx <= 0 || heightPx <= 0) return 1 to 1
    val pixels = widthPx.toLong() * heightPx.toLong()
    if (pixels <= maxPixels) return widthPx to heightPx
    val scale = sqrt(maxPixels.toDouble() / pixels.toDouble())
    return (widthPx * scale).toInt().coerceAtLeast(1) to
        (heightPx * scale).toInt().coerceAtLeast(1)
}
