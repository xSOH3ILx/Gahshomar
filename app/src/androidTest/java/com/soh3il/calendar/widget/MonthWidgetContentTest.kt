package com.soh3il.calendar.widget

import android.content.Context
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.test.core.app.ApplicationProvider
import com.soh3il.calendar.R
import com.soh3il.core.jalali.JalaliDate
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthWidgetContentTest {
    @Test fun monthCanvasRendersAndInteractiveCellsDescribeDays() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = JalaliDate(1405, 8, 23)
        val root = WidgetRenderer.render(
            context,
            WidgetKind.MONTH,
            123,
            WidgetSnapshot(today.toEpochMillis(8), emptyList()),
            SizeF(400f, 400f)
        ).apply(context, FrameLayout(context))

        val density = context.resources.displayMetrics.density
        val width = (400 * density).toInt()
        val height = (400 * density).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, width, height)

        val canvas = root.findViewById<ImageView>(R.id.month_grid_canvas)
        assertNotNull("Month grid bitmap is missing", canvas.drawable)

        val firstDay = JalaliDate(today.year, today.month, 1)
        val index = firstDay.dayOfWeek - 1
        val cell = root.findViewById<View>(context.resources.getIdentifier("month_cell_$index", "id", context.packageName))
        assertTrue("Interactive day has no size", cell.width > 0 && cell.height > 0)
        assertTrue("Interactive day has no description", !cell.contentDescription.isNullOrBlank())
    }
}
