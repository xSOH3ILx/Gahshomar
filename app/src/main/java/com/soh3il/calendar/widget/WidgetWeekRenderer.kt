package com.soh3il.calendar.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.soh3il.calendar.R
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.CalendarOccurrences
import com.soh3il.core.jalali.IranianHolidays
import kotlin.math.roundToInt

internal object WidgetWeekRenderer {
    fun week(context: Context, id: Int, data: WidgetSnapshot, size: SizeF, options: WidgetOptions): RemoteViews {
        val colors = WidgetSurface.palette(context, options)
        val first = CalendarOccurrences.weekStart(data.today)
        val last = first.plusDays(6)
        val occurrences = if (options.showReminders) data.occurrences(first, 7) else emptyList()
        val counts = occurrences.groupingBy { it.date }.eachCount()
        val next = occurrences.firstOrNull { it.date > data.today || it.date == data.today && it.upcoming(data.now) }
        val warning = (0..6).any { !IranianHolidays.hasOfficialLunarHolidays(first.plusDays(it.toLong()).year) }
        val weekdayRowHeight = 22
        val available = size.height - 60 - weekdayRowHeight - if (warning) 32 else 0
        val showNext = available >= 96f && next != null
        val gridHeight = available - if (showNext) 48 else 0
        val interactive = size.width - 20 >= 7 * 48 && gridHeight >= 48
        val weekLabel = if (first.month == last.month) {
            "هفتهٔ ${first.day.toPersianDigits()} تا ${last.day.toPersianDigits()} ${last.monthNameFa}"
        } else {
            "هفتهٔ ${first.monthNameFa} - ${last.monthNameFa}"
        }

        return RemoteViews(context.packageName, R.layout.widget_calendar_week).apply {
            WidgetSurface.apply(context, this, size, options)
            val summary = if (showNext) "${next.date.dayOfWeekNameFa}، ${next.label(options)}" else ""
            WidgetSurface.text(this, R.id.week_next_event, summary, colors.text, 12f, options)
            setContentDescription(R.id.week_next_event, summary)
            setViewVisibility(R.id.week_next_event, if (showNext) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(R.id.week_next_event, next?.takeIf { showNext }?.let {
                WidgetNavigation.pending(context, id, it.destination())
            })
            WidgetSurface.fittedText(
                context, this, R.id.week_warning, if ((0..6).any { first.plusDays(it.toLong()).year == 1407 }) "تعطیلات قمری برآوردی است" else "تعطیلات قمری این هفته کامل نیست",
                colors.holiday, size.width - 20, 24f, 11f, options, minSp = 11f,
            )
            setViewVisibility(R.id.week_warning, if (warning) View.VISIBLE else View.GONE)
            WidgetSurface.fittedText(
                context, this, R.id.week_title, weekLabel, colors.text,
                (size.width - 124f).coerceAtLeast(72f), 40f, 15f, options, bold = true, minSp = 10.5f,
            )
            WidgetSurface.configure(context, this, id, colors, bgViewId = R.id.widget_configure_bg)
            WidgetSurface.tint(this, R.id.week_add_bg, colors.surfaceContainerHigh)
            WidgetSurface.tint(this, R.id.widget_add, colors.accent)
            setOnClickPendingIntent(R.id.widget_add, WidgetNavigation.pending(context, id, WidgetDestination(data.today, add = true)))
            setOnClickPendingIntent(R.id.week_widget_root, WidgetNavigation.pending(context, id, WidgetDestination(data.today)))
            val colWidthDp = ((size.width - 20f) / 7f).coerceAtLeast(24f)
            val fullWeekdaySp = WidgetSurface.fitText(context, "چهارشنبه", colWidthDp, 22f, 12f * options.textScale, bold = true, minSp = 4f)
            val useFullWeekdays = fullWeekdaySp >= 11f
            val weekdaySp = if (useFullWeekdays) {
                fullWeekdaySp
            } else {
                WidgetSurface.fitText(context, "پ", colWidthDp, 22f, 12f * options.textScale, bold = true, minSp = 8.5f)
            }
            for (index in 0..6) {
                val date = first.plusDays(index.toLong())
                val label = if (useFullWeekdays) date.dayOfWeekNameFa else date.dayOfWeekNameFa.first().toString()
                setTextViewText(WidgetViewIds.weekWeekdays[index], label)
                setTextColor(WidgetViewIds.weekWeekdays[index], if (index == 6) colors.holiday else colors.secondary)
                setTextViewTextSize(WidgetViewIds.weekWeekdays[index], TypedValue.COMPLEX_UNIT_SP, weekdaySp)
            }
            val density = context.resources.displayMetrics.density
            val (bitmapWidth, bitmapHeight) = boundedBitmapSize(
                ((size.width - 20) * density).roundToInt(),
                (gridHeight * density).roundToInt()
            )
            val bitmap = MonthGridPainter.render(
                context = context,
                widthPx = bitmapWidth,
                heightPx = bitmapHeight,
                rows = 1,
                cells = (0..6).map { offset ->
                    val date = first.plusDays(offset.toLong())
                    MonthCell(
                        day = date.day,
                        isToday = date == data.today,
                        isHoliday = date.dayOfWeek == 7 || data.occasions(date).any { it.isHoliday },
                        hasReminder = (counts[date] ?: 0) > 0,
                    )
                },
                colors = colors,
                textScale = options.textScale,
            )
            setImageViewBitmap(WidgetViewIds.weekGridCanvas, bitmap)
            setViewVisibility(R.id.week_cells, if (interactive) View.VISIBLE else View.GONE)
            if (interactive) {
                WidgetViewIds.weekCells.forEachIndexed { index, overlay ->
                    val date = first.plusDays(index.toLong())
                    val holiday = date.dayOfWeek == 7 || data.occasions(date).any { it.isHoliday }
                    setContentDescription(overlay, WidgetDateRenderers.description(date, data.today, holiday, counts[date] ?: 0))
                    setOnClickPendingIntent(overlay, WidgetNavigation.pending(context, id, WidgetDestination(date)))
                }
            } else {
                WidgetViewIds.weekCells.forEach { overlay ->
                    setContentDescription(overlay, "")
                    setOnClickPendingIntent(overlay, null)
                }
            }
        }
    }

}
