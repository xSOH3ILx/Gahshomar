package com.soh3il.calendar.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetBitmapBoundsTest {

    @Test
    fun smallBitmapsAreNotResized() {
        assertEquals(400 to 300, boundedBitmapSize(400, 300))
    }

    @Test
    fun largeBitmapsStayWithinThePixelBudget() {
        val (width, height) = boundedBitmapSize(4_000, 3_000, 3_000_000)
        assertTrue(width.toLong() * height.toLong() <= 3_000_000L)
        assertTrue(width in 1..4_000)
        assertTrue(height in 1..3_000)
    }

    @Test
    fun invalidSizesCollapseToOnePixel() {
        assertEquals(1 to 1, boundedBitmapSize(0, 500))
    }
}
