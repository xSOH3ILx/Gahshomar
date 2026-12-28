package com.soh3il.calendar.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.toColorInt
import com.soh3il.calendar.R
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.DateConverter
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import kotlin.math.roundToInt

internal object WidgetDateRenderers {
    fun compact(context: Context, id: Int, data: WidgetSnapshot, size: SizeF, options: WidgetOptions): RemoteViews {
        val colors = WidgetSurface.palette(context, options)
        val occasionsToday = data.occasions(data.today)
        val isHolidayToday = data.today.dayOfWeek == 7 || occasionsToday.any { it.isHoliday }
        val pillBg = if (isHolidayToday) colors.holidayContainer else colors.accentContainer
        val pillInk = if (isHolidayToday) colors.onHolidayContainer else colors.onAccentContainer
        val todayCount = if (options.showReminders) data.occurrences(data.today, 1).count { it.upcoming(data.now) } else 0

        val innerWidthDp = (size.width - 24f).coerceAtLeast(48f)
        val daySizeDesired = if (size.height < 110f) 24f else 30f
        val daySizeMax = ((size.height - 46f).coerceAtLeast(22f) * 0.48f).coerceAtLeast(18f)
        val daySizeSp = (daySizeDesired * options.textScale).coerceAtMost(daySizeMax)

        return RemoteViews(context.packageName, R.layout.widget_calendar_compact).apply {
            WidgetSurface.apply(context, this, size, options)
            WidgetSurface.tint(this, R.id.compact_pill_bg, pillBg)
            WidgetSurface.fittedText(context, this, R.id.compact_day_of_week, data.today.dayOfWeekNameFa, pillInk, innerWidthDp, 18f, 11.5f, options, minSp = 8.5f)
            setTextViewText(R.id.compact_day_number, data.today.day.toPersianDigits())
            setTextColor(R.id.compact_day_number, pillInk)
            setTextViewTextSize(R.id.compact_day_number, TypedValue.COMPLEX_UNIT_SP, daySizeSp)
            WidgetSurface.fittedText(context, this, R.id.compact_month_name, data.today.monthNameFa, pillInk, innerWidthDp, 20f, 12.5f, options, bold = true, minSp = 9f)
            setViewVisibility(R.id.compact_day_of_week, if (size.height >= 110) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.compact_month_name, if (size.height >= 96) View.VISIBLE else View.GONE)
            if (todayCount > 0 && size.height >= 132) {
                WidgetSurface.fittedText(context, this, R.id.compact_reminder_badge, "${todayCount.toPersianDigits()} یادآور", pillInk, innerWidthDp, 24f, 11f, options, minSp = 11f)
                setViewVisibility(R.id.compact_reminder_badge, View.VISIBLE)
            } else {
                setViewVisibility(R.id.compact_reminder_badge, View.GONE)
            }
            setContentDescription(R.id.compact_widget_root, description(data.today, data.today, isHolidayToday, todayCount))
            setOnClickPendingIntent(R.id.compact_widget_root, WidgetNavigation.pending(context, id, WidgetDestination(data.today)))
        }
    }

    fun daily(context: Context, id: Int, data: WidgetSnapshot, size: SizeF, options: WidgetOptions): RemoteViews {
        val colors = WidgetSurface.palette(context, options)
        val occasionsToday = data.occasions(data.today)
        val isHolidayToday = data.today.dayOfWeek == 7 || occasionsToday.any { it.isHoliday }
        val heroBg = if (isHolidayToday) colors.holidayContainer else colors.accentContainer
        val heroInk = if (isHolidayToday) colors.onHolidayContainer else colors.onAccentContainer
        val heroTextWidthDp = 80f
        val showQuickAdd = size.width >= 265f
        val detailsWidthDp = (size.width - 128f).coerceAtLeast(96f)
        val yearTitleWidthDp = (detailsWidthDp - if (showQuickAdd) 48f else 0f).coerceAtLeast(72f)
        val heroDaySizeSp = ((if (size.height < 120f) 26f else 34f) * options.textScale)
            .coerceAtMost(((size.height - 52f).coerceAtLeast(24f) * 0.48f).coerceAtLeast(22f))

        return RemoteViews(context.packageName, R.layout.widget_calendar_m3).apply {
            WidgetSurface.apply(context, this, size, options)
            WidgetSurface.tint(this, R.id.daily_hero_bg, heroBg)
            WidgetSurface.tint(this, R.id.daily_details_bg, colors.surfaceContainerHigh)
            setTextViewText(R.id.widget_day_number, data.today.day.toPersianDigits())
            setTextColor(R.id.widget_day_number, heroInk)
            setTextViewTextSize(R.id.widget_day_number, TypedValue.COMPLEX_UNIT_SP, heroDaySizeSp)
            WidgetSurface.fittedText(context, this, R.id.widget_day_of_week, data.today.dayOfWeekNameFa, heroInk, heroTextWidthDp, 18f, 11.5f, options, bold = true, minSp = 8.5f)
            WidgetSurface.fittedText(context, this, R.id.widget_month_name, data.today.monthNameFa, heroInk, heroTextWidthDp, 20f, 13f, options, bold = true, minSp = 9f)
            setViewVisibility(R.id.widget_day_of_week, if (size.height >= 120) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_month_name, if (size.height >= 100) View.VISIBLE else View.GONE)
            WidgetSurface.fittedText(context, this, R.id.widget_year_title, "${data.today.year.toPersianDigits()} خورشیدی", colors.text, yearTitleWidthDp, 24f, 15f, options, bold = true, minSp = 11f)

            setViewVisibility(R.id.daily_add_container, if (showQuickAdd) View.VISIBLE else View.GONE)
            if (showQuickAdd) {
                WidgetSurface.tint(this, R.id.daily_add_bg, colors.surfaceContainerHighest)
                WidgetSurface.tint(this, R.id.widget_add, colors.accent)
                setOnClickPendingIntent(R.id.widget_add, WidgetNavigation.pending(context, id, WidgetDestination(data.today, add = true)))
            }

            val dates = buildList {
                if (options.showGregorian) add(DateConverter.getGregorianFormattedFa(data.today).toPersianDigits())
                if (options.showHijri) add(DateConverter.getHijriFormatted(data.today).toPersianDigits())
            }.joinToString("\u200F · \u200F")
            WidgetSurface.fittedText(context, this, R.id.widget_other_dates, dates, colors.secondary, detailsWidthDp, 18f, 11.5f, options, minSp = 8.5f)
            setViewVisibility(R.id.widget_other_dates, if (dates.isNotEmpty() && size.height >= 120) View.VISIBLE else View.GONE)

            val occasions = occasionsToday.joinToString("، ") { it.titleFa }
            val incompleteLunar = !IranianHolidays.hasOfficialLunarHolidays(data.today.year)
            val occasionText = if (incompleteLunar) {
                listOf(occasions, if (IranianHolidays.hasLunarData(data.today.year)) "تعطیلات قمری برآوردی است" else "تعطیلات قمری این سال کامل نیست").filter { it.isNotEmpty() }.joinToString("؛ ")
            } else {
                occasions.ifEmpty { "امروز مناسبتی ثبت نشده" }
            }
            val occasionColor = if (isHolidayToday) colors.holiday else colors.secondary
            WidgetSurface.text(this, R.id.widget_occasion, occasionText, occasionColor, 11.5f, options)
            setViewVisibility(R.id.widget_occasion, if (options.showOccasions && size.height >= 135) View.VISIBLE else View.GONE)

            val next = if (options.showReminders) data.nextToday() else null
            setOnClickPendingIntent(R.id.widget_reminders_summary, next?.let {
                WidgetNavigation.pending(context, id, it.destination())
            })
            val summary = next?.label(options) ?: "یادآور دیگری برای امروز ندارید"
            WidgetSurface.text(this, R.id.widget_reminders_summary, summary, colors.text, 11.5f, options)
            setViewVisibility(R.id.widget_reminders_summary, if (options.showReminders) View.VISIBLE else View.GONE)
            setContentDescription(R.id.widget_root, WidgetSurface.fullDate(data.today) + if (options.showReminders) "، $summary" else "")
            setOnClickPendingIntent(R.id.widget_root, WidgetNavigation.pending(context, id, WidgetDestination(data.today)))
        }
    }

    fun month(context: Context, id: Int, data: WidgetSnapshot, size: SizeF, options: WidgetOptions): RemoteViews {
        val month = options.monthJdn?.let(JalaliDate::fromJdn) ?: data.today
        val isCurrentMonth = month.year == data.today.year && month.month == data.today.month
        val first = JalaliDate(month.year, month.month, 1)
        val last = first.plusDays(first.daysInMonth - 1L)
        val colors = WidgetSurface.palette(context, options)
        val occurrences = if (options.showReminders) data.occurrences(first, first.daysInMonth) else emptyList()
        val counts = occurrences.groupingBy { it.date }.eachCount()
        val eventsByDate = occurrences.groupBy { it.date }
        val rows = (first.dayOfWeek - 1 + first.daysInMonth + 6) / 7
        val warning = !IranianHolidays.hasOfficialLunarHolidays(first.year)
        val gridHeight = size.height - 80 - if (warning) 32 else 0
        val numbers = options.weekNumbers && size.width >= 390f && gridHeight / rows >= 30f
        val gridWidth = size.width - 20 - if (numbers) 34 else 0
        val interactive = gridWidth >= 7 * 48 && gridHeight >= rows * 48
        val showAdd = size.width >= 300f
        val showEventLabels = !options.simpleMonth && options.showReminders && !options.hideTitles &&
            size.width >= 320f && gridHeight / rows >= 44f
        val titleText = if (isCurrentMonth) {
            "${month.monthNameFa} ${month.year.toPersianDigits()}"
        } else {
            "${month.monthNameFa} ${month.year.toPersianDigits()} · امروز"
        }

        return RemoteViews(context.packageName, R.layout.widget_calendar_month).apply {
            WidgetSurface.apply(context, this, size, options)
            WidgetSurface.fittedText(
                context, this, R.id.month_warning, if (IranianHolidays.hasLunarData(first.year)) "تعطیلات قمری برآوردی است" else "تعطیلات قمری این سال کامل نیست",
                colors.holiday, size.width - 20, 24f, 11f, options, minSp = 11f,
            )
            setViewVisibility(R.id.month_warning, if (warning) View.VISIBLE else View.GONE)

            val titleWidthDp = (size.width - (if (showAdd) 228f else 180f)).coerceAtLeast(48f)
            val titleDesired = if (isCurrentMonth) 16f else 15f
            val subtitle = gregorianMonthRange(first, last)
            val showSubtitle = titleWidthDp >= 120f &&
                context.resources.configuration.fontScale * options.textScale <= 1.15f
            setViewVisibility(R.id.month_subtitle, if (showSubtitle) View.VISIBLE else View.GONE)
            setContentDescription(R.id.month_title, "$titleText، $subtitle، بازگشت به ماه جاری")
            setTextViewText(R.id.month_subtitle, subtitle)
            setTextColor(R.id.month_subtitle, colors.secondary)
            if (isCurrentMonth) {
                setViewVisibility(R.id.month_title_bg, View.GONE)
                WidgetSurface.fittedText(context, this, R.id.month_title, titleText, colors.text, titleWidthDp, 36f, titleDesired, options, bold = true, minSp = 7.5f)
            } else {
                setViewVisibility(R.id.month_title_bg, View.VISIBLE)
                WidgetSurface.tint(this, R.id.month_title_bg, colors.accentContainer)
                WidgetSurface.fittedText(context, this, R.id.month_title, titleText, colors.onAccentContainer, titleWidthDp - 4f, 36f, titleDesired, options, bold = true, minSp = 7.5f)
            }
            setOnClickPendingIntent(R.id.month_widget_root, WidgetNavigation.pending(context, id, WidgetDestination(first)))
            WidgetSurface.configure(context, this, id, colors, bgViewId = R.id.widget_configure_bg)
            WidgetSurface.tint(this, R.id.month_previous_bg, colors.surfaceContainerHigh)
            WidgetSurface.tint(this, R.id.month_next_bg, colors.surfaceContainerHigh)
            WidgetSurface.tint(this, R.id.month_previous, colors.accent)
            WidgetSurface.tint(this, R.id.month_next, colors.accent)
            setOnClickPendingIntent(R.id.month_previous, WidgetProvider.monthAction(context, id, -1))
            setOnClickPendingIntent(R.id.month_next, WidgetProvider.monthAction(context, id, 1))
            setOnClickPendingIntent(R.id.month_title, WidgetProvider.monthAction(context, id, 0))
            setViewVisibility(R.id.month_add_container, if (showAdd) View.VISIBLE else View.GONE)
            if (showAdd) {
                WidgetSurface.tint(this, R.id.month_add_bg, colors.surfaceContainerHigh)
                WidgetSurface.tint(this, R.id.month_add, colors.accent)
                setOnClickPendingIntent(
                    R.id.month_add,
                    WidgetNavigation.pending(context, id, WidgetDestination(data.today, add = true)),
                )
            }
            val colWidthDp = (gridWidth / 7f).coerceAtLeast(24f)
            setViewVisibility(R.id.month_week_label, if (numbers) View.VISIBLE else View.GONE)
            val yearStart = JalaliDate(first.year, 1, 1)
            val firstWeek = ((first.toJdn() - yearStart.toJdn() + yearStart.dayOfWeek - 1) / 7 + 1).toInt()
            val weekPadding = if (numbers) (34 * context.resources.displayMetrics.density).roundToInt() else 0
            setViewPadding(R.id.month_touch_grid, 0, 0, weekPadding, 0)
            if (numbers) WidgetSurface.fittedText(
                context, this, R.id.month_week_label, "هفته", colors.secondary, 34f, 20f, 11f, options
            )
            val weekdaySp = WidgetSurface.fitText(context, "پ", colWidthDp, 20f,
                12.5f * options.textScale, bold = true, minSp = 9f)
            for (index in 0..6) {
                setTextColor(WidgetViewIds.weekdays[index], if (index == 6) colors.holiday else colors.secondary)
                setTextViewTextSize(WidgetViewIds.weekdays[index], TypedValue.COMPLEX_UNIT_SP, weekdaySp)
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
                rows = rows,
                firstWeek = firstWeek,
                weekWidthPx = if (numbers) bitmapWidth * 34f / (size.width - 20) else 0f,
                cells = List(rows * 7) { index ->
                    val date = first.plusDays((index - (first.dayOfWeek - 1)).toLong())
                    val inMonth = date.year == month.year && date.month == month.month
                    val dayEvents = if (inMonth) eventsByDate[date].orEmpty() else emptyList()
                    val event = dayEvents.firstOrNull()
                    val eventLabel = event?.let { first ->
                        val extra = dayEvents.size - 1
                        if (extra > 0) "${first.reminder.title} +${extra.toPersianDigits()}" else first.reminder.title
                    }
                    MonthCell(
                        day = date.day,
                        isToday = date == data.today,
                        isHoliday = inMonth && (date.dayOfWeek == 7 || data.occasions(date).any { it.isHoliday }),
                        hasReminder = inMonth && (counts[date] ?: 0) > 0,
                        isOutsideMonth = !inMonth,
                        eventLabel = if (showEventLabels) eventLabel else null,
                        eventColor = event?.reminder?.colorHex?.let(::parseWidgetColor),
                    )
                },
                colors = colors,
                textScale = options.textScale,
            )
            setImageViewBitmap(R.id.month_grid_canvas, bitmap)
            setViewVisibility(R.id.month_touch_grid, if (interactive) View.VISIBLE else View.GONE)
            if (interactive) {
                for (index in 35..41) {
                    setViewVisibility(WidgetViewIds.monthCells[index], if (rows == 6) View.VISIBLE else View.GONE)
                }
                for (row in 0 until rows) for (column in 0..6) {
                    val date = first.plusDays((row * 7 + column - (first.dayOfWeek - 1)).toLong())
                    val overlay = WidgetViewIds.monthCells[row * 7 + column]
                    val inMonth = date.year == month.year && date.month == month.month
                    val holiday = inMonth && (date.dayOfWeek == 7 || data.occasions(date).any { it.isHoliday })
                    val event = eventsByDate[date]?.firstOrNull()?.takeIf { showEventLabels && inMonth }
                    val destination = event?.destination() ?: WidgetDestination(date)
                    val hint = buildList {
                        add(if (inMonth) description(date, data.today, holiday, counts[date] ?: 0) else WidgetSurface.fullDate(date))
                        if (numbers) add("هفتهٔ ${(firstWeek + row).toPersianDigits()}")
                        if (event != null) add(event.label(options))
                    }
                    setContentDescription(overlay, hint.joinToString("، "))
                    setOnClickPendingIntent(overlay, WidgetNavigation.pending(context, id, destination))
                }
            }
        }
    }

    private fun gregorianMonthRange(first: JalaliDate, last: JalaliDate): String {
        val firstGregorian = DateConverter.fromJalali(first.year, first.month, first.day).gregorian
        val lastGregorian = DateConverter.fromJalali(last.year, last.month, last.day).gregorian
        val firstName = DateConverter.GREGORIAN_MONTHS_FA.getOrElse(firstGregorian.monthValue - 1) { "" }
        val lastName = DateConverter.GREGORIAN_MONTHS_FA.getOrElse(lastGregorian.monthValue - 1) { "" }
        return if (firstGregorian.year == lastGregorian.year && firstGregorian.monthValue == lastGregorian.monthValue) {
            "$firstName ${firstGregorian.year.toPersianDigits()}"
        } else if (firstGregorian.year == lastGregorian.year) {
            "$firstName تا $lastName ${lastGregorian.year.toPersianDigits()}"
        } else {
            "$firstName ${firstGregorian.year.toPersianDigits()} تا $lastName ${lastGregorian.year.toPersianDigits()}"
        }
    }

    private fun parseWidgetColor(value: String): Int? =
        runCatching { value.toColorInt() }.getOrNull()

    internal fun description(date: JalaliDate, today: JalaliDate, holiday: Boolean, count: Int): String = buildList {
        add(WidgetSurface.fullDate(date))
        if (date == today) add("امروز")
        if (holiday) add("تعطیل")
        if (count > 0) add("دارای ${count.toPersianDigits()} یادآور")
    }.joinToString("، ")
}
