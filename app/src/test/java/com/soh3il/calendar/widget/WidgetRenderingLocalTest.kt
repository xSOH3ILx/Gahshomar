package com.soh3il.calendar.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.soh3il.calendar.R
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Reminder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetRenderingLocalTest {
    private val date = JalaliDate(1405, 8, 23)
    private fun context(scale: Float = 1f): Context {
        val app = RuntimeEnvironment.getApplication()
        return app.createConfigurationContext(Configuration(app.resources.configuration).apply { fontScale = scale })
    }

    private fun render(kind: WidgetKind, width: Int, height: Int, scale: Float, options: WidgetOptions = WidgetOptions(), reminders: List<Reminder> = emptyList()): View {
        val context = context(scale)
        val views = WidgetRenderer.render(context, kind, 123, WidgetSnapshot(date.toEpochMillis(10), reminders), SizeF(width.toFloat(), height.toFloat()), options)
        val root = views.apply(context, FrameLayout(context))
        val density = context.resources.displayMetrics.density
        root.measure(View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        return root
    }

    @Test fun monthFitsBothSizesAndPersianLargeFont() {
        for ((width, height) in listOf(250 to 180, 400 to 400)) for (font in listOf(1f, 1.5f)) {
            val root = render(WidgetKind.MONTH, width, height, font)
            val density = root.resources.displayMetrics.density
            val canvas = root.findViewById<ImageView>(WidgetViewIds.monthGridCanvas)
            assertTrue("Canvas missing", canvas.width > 0 && canvas.height > 0)
            val bitmap = canvas.drawable as android.graphics.drawable.BitmapDrawable
            assertTrue("Bitmap too small at $font", bitmap.bitmap.width >= 100 && bitmap.bitmap.height >= 100)
            for (id in listOf(R.id.month_previous, R.id.month_next, R.id.widget_configure)) {
                val target = root.findViewById<View>(id)
                assertTrue(target.width >= 48 * density && target.height >= 48 * density)
            }
        }
    }

    @Test fun monthTouchTargetsMatchTheRtlCanvasForFiveAndSixWeeks() {
        for (weeks in 5..6) {
            val first = (1..12).map { JalaliDate(1405, it, 1) }
                .first { (it.dayOfWeek - 1 + it.daysInMonth + 6) / 7 == weeks }
            val root = render(WidgetKind.MONTH, 420, 440, 1f, WidgetOptions(monthJdn = first.toJdn()))
            val canvas = root.findViewById<View>(R.id.month_grid_canvas)
            WidgetViewIds.monthCells.forEachIndexed { index, id ->
                val cell = root.findViewById<View>(id)
                if (index >= weeks * 7) {
                    assertEquals(View.GONE, cell.visibility)
                } else {
                    assertFalse(cell.contentDescription.isNullOrBlank())
                    assertEquals((6.5f - index % 7) * canvas.width / 7, cell.left + cell.width / 2f, 2f)
                    assertEquals((index / 7 + .5f) * canvas.height / weeks, cell.top + cell.height / 2f, 2f)
                    assertTrue(cell.hasOnClickListeners())
                }
            }
        }
    }

    @Test fun ordinaryOccasionIsNotColoredAsAHoliday() {
        val root = render(WidgetKind.MONTH, 400, 400, 1f)
        val friday = (1..date.daysInMonth).first { JalaliDate(date.year, date.month, it).dayOfWeek == 7 }
        val todayIndex = JalaliDate(date.year, date.month, 1).dayOfWeek - 1 + date.day - 1
        val fridayIndex = JalaliDate(date.year, date.month, 1).dayOfWeek - 1 + friday - 1
        // Per-day colors are baked into the canvas bitmap; verify by sampling pixels.
        val canvas = root.findViewById<ImageView>(WidgetViewIds.monthGridCanvas)
        val bitmap = (canvas.drawable as android.graphics.drawable.BitmapDrawable).bitmap
        val cellWidth = bitmap.width / 7f
        val rows = (JalaliDate(date.year, date.month, 1).dayOfWeek - 1 + date.daysInMonth + 6) / 7
        val cellHeight = bitmap.height / rows.toFloat()
        val todayPixel = bitmap.getPixel((((6 - (todayIndex % 7)) + 0.5f) * cellWidth).toInt(), (((todayIndex / 7) + 0.5f) * cellHeight).toInt())
        val fridayPixel = bitmap.getPixel((((6 - (fridayIndex % 7)) + 0.5f) * cellWidth).toInt(), (((fridayIndex / 7) + 0.5f) * cellHeight).toInt())
        val palette = WidgetSurface.palette(root.context, WidgetOptions())
        assertEquals(palette.holiday, fridayPixel)
        assertEquals(palette.accent, todayPixel)
    }

    @Test fun allExpiredRemindersNeverAppearAsNext() {
        val past = Reminder(1, "عنوان خصوصی", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day, hour = 8, minute = 0)
        val root = render(WidgetKind.DAILY, 320, 180, 1f, reminders = listOf(past))
        assertEquals("یادآور دیگری برای امروز ندارید", root.findViewById<TextView>(R.id.widget_reminders_summary).text.toString())
    }

    @Test fun privacyOptionDoesNotExposeTheReminderTitle() {
        val future = Reminder(1, "عنوان خصوصی", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day, hour = 12, minute = 30)
        val root = render(WidgetKind.DAILY, 320, 180, 1f, options = WidgetOptions(hideTitles = true), reminders = listOf(future))
        assertFalse(root.findViewById<TextView>(R.id.widget_reminders_summary).text.toString().contains("عنوان خصوصی"))
        assertFalse(root.contentDescription.toString().contains("عنوان خصوصی"))
    }

    @Test fun themeAndAccentTextHaveReadableContrast() {
        for (theme in listOf(WidgetTheme.LIGHT, WidgetTheme.DARK)) for (accent in WidgetAccent.entries) {
            val color = WidgetSurface.palette(context(), WidgetOptions(theme = theme, accent = accent))
            assertTrue(ColorUtils.calculateContrast(color.text, color.surface) >= 4.5)
            assertTrue(ColorUtils.calculateContrast(color.holiday, color.surface) >= 4.5)
            assertTrue(ColorUtils.calculateContrast(color.onAccent, color.accent) >= 4.5)
        }
    }

    @Test fun agendaIsFutureBoundedAndPrivacyAware() {
        val past = Reminder(1, "گذشته", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day, hour = 8, minute = 0)
        val future = past.copy(id = 2, title = "خصوصی", hour = 11)
        val rows = WidgetAgendaRenderer.rows(WidgetSnapshot(date.toEpochMillis(10), listOf(past, future)), WidgetOptions(showOccasions = false, hideTitles = true))
        assertEquals(1, rows.size)
        assertEquals(2L, rows.single().destination.reminderId)
        assertFalse(rows.single().text.contains("خصوصی"))
    }

    @Test fun agendaCollectionRendersInTheRealHostView() {
        val context = context()
        val info = AppWidgetProviderInfo().apply {
            provider = WidgetKind.AGENDA.component(context)
            initialLayout = R.layout.widget_calendar_agenda
        }
        ReflectionHelpers.setField(info, "providerInfo", context.packageManager.getReceiverInfo(info.provider, 0))
        val host = AppWidgetHostView(context).apply { setAppWidget(123, info) }
        val source = Reminder(1, "نمونه", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day, hour = 12, minute = 0)
        val views = WidgetRenderer.render(context, WidgetKind.AGENDA, 123, WidgetSnapshot(date.toEpochMillis(10), listOf(source)), SizeF(400f, 300f), WidgetOptions(showOccasions = false))
        // Robolectric's HostView shadow inflates without its parent. Collection actions
        // require the actual host parent, as supplied by Android's RemoteViews.apply.
        host.addView(views.apply(context, host))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        host.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, 400, 300)
        val list = host.findViewById<android.widget.ListView>(R.id.agenda_list)
        assertNotNull(list)
        assertEquals(1, list.adapter.count)
        val folder = File("/tmp/soh3il-widget-review").apply { mkdirs() }
        val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bitmap))
        File(folder, "AGENDA-LIGHT.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun writeReviewImagesFromTheActualRemoteViews() {
        val folder = File("/tmp/soh3il-widget-review").apply { mkdirs() }
        for (kind in listOf(WidgetKind.COMPACT, WidgetKind.DAILY, WidgetKind.MONTH, WidgetKind.WEEK)) {
            for (theme in listOf(WidgetTheme.LIGHT, WidgetTheme.DARK)) {
                val width = if (kind == WidgetKind.COMPACT) 110 else 400
                val height = if (kind == WidgetKind.MONTH) 400 else if (kind == WidgetKind.COMPACT) 140 else 180
                val root = render(kind, width, height, 1f, WidgetOptions(theme = theme))
                val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bitmap))
                File(folder, "${kind.name}-${theme.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        assertTrue(File(folder, "MONTH-LIGHT.png").length() > 0)
    }
    @Test fun missingLunarDataIsVisibleOnMonthAndWeek() {
        val context = context()
        val future = JalaliDate(1408, 1, 2)
        val snapshot = WidgetSnapshot(future.toEpochMillis(10), emptyList())
        for ((kind, id) in listOf(WidgetKind.MONTH to R.id.month_warning, WidgetKind.WEEK to R.id.week_warning)) {
            val root = WidgetRenderer.render(context, kind, 123, snapshot, SizeF(400f, 300f), WidgetOptions())
                .apply(context, FrameLayout(context))
            val warning = root.findViewById<TextView>(id)
            assertEquals(View.VISIBLE, warning.visibility)
            assertTrue(warning.text.toString().contains("قمری"))
        }
    }
    @Test fun dailyWarningDoesNotDisappearWhenThereIsAnotherOccasion() {
        val context = context()
        val date = JalaliDate(1408, 1, 1)
        val root = WidgetRenderer.render(context, WidgetKind.DAILY, 123, WidgetSnapshot(date.toEpochMillis(10), emptyList()), SizeF(400f, 300f), WidgetOptions()).apply(context, FrameLayout(context))
        val text = root.findViewById<TextView>(R.id.widget_occasion).text.toString()
        assertTrue(text.contains("قمری"))
        assertTrue(text.contains("نوروز"))
    }

    @Test fun lunarWarningFitsTheWidgetWithLargeText() {
        val context = context(1.5f)
        val date = JalaliDate(1408, 1, 2)
        for ((kind, id) in listOf(WidgetKind.MONTH to R.id.month_warning, WidgetKind.WEEK to R.id.week_warning)) {
            val root = WidgetRenderer.render(context, kind, 123, WidgetSnapshot(date.toEpochMillis(10), emptyList()), SizeF(250f, 180f), WidgetOptions(textScale = 1.3f)).apply(context, FrameLayout(context))
            val density = context.resources.displayMetrics.density
            root.measure(View.MeasureSpec.makeMeasureSpec((250 * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((180 * density).toInt(), View.MeasureSpec.EXACTLY))
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            val warning = root.findViewById<TextView>(id)
            assertTrue("warning clipped for $kind", warning.layout.height <= warning.height - warning.compoundPaddingTop - warning.compoundPaddingBottom)
        }
    }

    @Test fun agendaCountdownPillAppearsWhenShowCountdownEnabled() {
        val future = date.plusDays(2)
        val counted = Reminder(
            id = 7,
            title = "رویداد شمارش",
            jalaliYear = future.year,
            jalaliMonth = future.month,
            jalaliDay = future.day,
            hour = 15,
            minute = 0,
            showCountdown = true,
        )
        val plain = counted.copy(id = 8, title = "عادی", showCountdown = false)
        val snapshot = WidgetSnapshot(date.toEpochMillis(10), listOf(counted, plain))
        val rows = WidgetAgendaRenderer.rows(snapshot, WidgetOptions(showOccasions = false))
        assertEquals(2, rows.size)
        assertNotNull(rows[0].countdownLabel)
        assertNull(rows[1].countdownLabel)

        val countedView = WidgetAgendaRenderer.row(context(), rows[0], WidgetOptions()).apply(context(), FrameLayout(context()))
        val plainView = WidgetAgendaRenderer.row(context(), rows[1], WidgetOptions()).apply(context(), FrameLayout(context()))
        assertEquals(View.VISIBLE, countedView.findViewById<View>(R.id.agenda_countdown_container).visibility)
        assertEquals(View.GONE, plainView.findViewById<View>(R.id.agenda_countdown_container).visibility)
    }

    @Test fun compactWidgetRespectsReminderBadgeToggleAndPrivacy() {
        val future = Reminder(1, "عنوان محرمانه", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day, hour = 14, minute = 0)
        val shown = render(WidgetKind.COMPACT, 110, 145, 1f, WidgetOptions(showReminders = true, hideTitles = true), listOf(future))
        val badge = shown.findViewById<TextView>(R.id.compact_reminder_badge)
        assertEquals(View.VISIBLE, badge.visibility)
        assertFalse(badge.text.toString().contains("عنوان محرمانه"))
        assertFalse(shown.contentDescription.toString().contains("عنوان محرمانه"))

        val hidden = render(WidgetKind.COMPACT, 110, 145, 1f, WidgetOptions(showReminders = false), listOf(future))
        assertEquals(View.GONE, hidden.findViewById<View>(R.id.compact_reminder_badge).visibility)
    }

    @Test fun longPersianNamesAndTitlesFitWithoutClippingAtLargeScale() {
        // 1405-02-02 (Ordibehesht 2, Wednesday = چهارشنبه / اردیبهشت) exercises longest Persian labels.
        val wednesdayOrdibehesht = JalaliDate(1405, 2, 2)
        val snapshot = WidgetSnapshot(wednesdayOrdibehesht.toEpochMillis(10), emptyList())
        val scaleOptions = WidgetOptions(textScale = 1.3f)
        val scaledContext = context(1.2f)

        fun assertFits(kind: WidgetKind, width: Int, height: Int, viewIds: List<Int>) {
            val root = WidgetRenderer.render(scaledContext, kind, 404, snapshot, SizeF(width.toFloat(), height.toFloat()), scaleOptions)
                .apply(scaledContext, FrameLayout(scaledContext))
            val density = scaledContext.resources.displayMetrics.density
            root.measure(
                View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY),
            )
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            for (viewId in viewIds) {
                val tv = root.findViewById<TextView>(viewId)
                if (tv.visibility == View.VISIBLE && tv.text.isNotEmpty() && tv.layout != null) {
                    assertEquals("Ellipsis on $kind viewId=$viewId text='${tv.text}'", 0, tv.layout.getEllipsisCount(0))
                }
            }
        }

        assertFits(WidgetKind.COMPACT, 110, 140, listOf(R.id.compact_day_of_week, R.id.compact_month_name, R.id.compact_day_number))
        assertFits(WidgetKind.DAILY, 280, 145, listOf(R.id.widget_day_of_week, R.id.widget_month_name, R.id.widget_year_title))
        assertFits(WidgetKind.MONTH, 260, 220, listOf(R.id.month_title) + WidgetViewIds.weekdays.toList())
        assertFits(WidgetKind.WEEK, 250, 140, listOf(R.id.week_title) + WidgetViewIds.weekWeekdays.toList())
        assertFits(WidgetKind.AGENDA, 240, 200, listOf(R.id.agenda_title))
    }


    @Test fun monthSubtitleFitsOrIsIncludedInAccessibleTitle() {
        for (scale in listOf(1f, 1.5f)) {
            val root = render(WidgetKind.MONTH, 400, 400, scale)
            val sub = root.findViewById<TextView>(R.id.month_subtitle)
            val title = root.findViewById<TextView>(R.id.month_title)
            assertTrue(title.contentDescription.contains(sub.text))
            if (scale == 1f) assertEquals(View.VISIBLE, sub.visibility)
            if (sub.visibility == View.VISIBLE) assertTrue(sub.layout.height <= sub.height)
        }
    }

    @Test fun agendaGroupsTodayIncludesSilentEventsAndHonorsHorizon() {
        val early = Reminder(11, "عنوان خصوصی", jalaliYear = date.year, jalaliMonth = date.month,
            jalaliDay = date.day, hour = 9, minute = 30, durationMinutes = 90, isEnabled = false)
        val later = date.plusDays(13)
        val snapshot = WidgetSnapshot(date.toEpochMillis(10), listOf(early, early.copy(id = 12, allDay = true,
            durationMinutes = 1440), early.copy(id = 13, durationMinutes = 30),
            early.copy(id = 14, jalaliYear = later.year, jalaliMonth = later.month, jalaliDay = later.day)))
        val options = WidgetOptions(showOccasions = false, hideTitles = true)
        val week = WidgetAgendaRenderer.rows(snapshot, options)
        assertEquals(listOf(12L, 11L), week.map { it.destination.reminderId })
        val rows = WidgetAgendaRenderer.rows(snapshot, options.copy(agendaDays = 14))
        assertEquals(listOf(true, false, true), rows.map { it.showDate })
        assertEquals(later, rows.last().destination.date)
        val row = WidgetAgendaRenderer.row(context(), rows[1], options).apply(context(), FrameLayout(context()))
        assertEquals(View.GONE, row.findViewById<TextView>(R.id.agenda_date).visibility)
        assertFalse(row.contentDescription.toString().contains(early.title))
        assertFalse(row.findViewById<TextView>(R.id.agenda_text).text.contains(early.title))
        assertTrue(row.contentDescription.toString().contains("۰۹:۳۰"))
    }

    @Test fun monthAndWeekAdaptWithoutRevealingTitles() {
        val event = Reminder(1, "خصوصی", jalaliYear = date.year, jalaliMonth = date.month,
            jalaliDay = date.day, hour = 12, minute = 30, durationMinutes = 60)
        val options = WidgetOptions(hideTitles = true, weekNumbers = true)
        val large = render(WidgetKind.MONTH, 440, 450, 1.5f, options, listOf(event))
        val small = render(WidgetKind.MONTH, 260, 200, 1.5f, options, listOf(event))
        assertEquals(View.VISIBLE, large.findViewById<View>(R.id.month_week_label).visibility)
        assertEquals(View.GONE, small.findViewById<View>(R.id.month_week_label).visibility)
        assertTrue(large.findViewById<View>(WidgetViewIds.monthCells[10]).contentDescription.toString().contains("هفتهٔ"))
        for (cell in WidgetViewIds.monthCells) {
            assertFalse(large.findViewById<View>(cell).contentDescription.toString().contains(event.title))
        }
        val week = render(WidgetKind.WEEK, 420, 230, 1.5f, options, listOf(event))
        val next = week.findViewById<TextView>(R.id.week_next_event)
        assertEquals(View.VISIBLE, next.visibility)
        assertTrue(next.text.contains("۱۲:۳۰"))
        assertFalse(next.contentDescription.toString().contains(event.title))
        assertFalse(next.text.contains(event.title))
        assertEquals(View.GONE, render(WidgetKind.WEEK, 250, 140, 1f, options, listOf(event))
            .findViewById<TextView>(R.id.week_next_event).visibility)
    }

    @Test fun overnightEventsRemainVisibleUntilTheirExclusiveEnd() {
        val r = Reminder(8, "شب", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day,
            hour = 23, minute = 30, durationMinutes = 60, isEnabled = false)
        val tomorrow = date.plusDays(1)
        val options = WidgetOptions(showOccasions = false)
        fun rows(minute: Int) = WidgetAgendaRenderer.rows(WidgetSnapshot(tomorrow.toEpochMillis(0, minute), listOf(r)), options)
        assertEquals(tomorrow, rows(29).single().destination.date)
        assertTrue(rows(30).isEmpty())
    }

    @Test fun largeAgendaKeepsBoundAndLinkToCalendar() {
        val events = List(280) { Reminder(it + 1L, "عنوان", jalaliYear = date.year, jalaliMonth = date.month,
            jalaliDay = date.day, hour = 12, minute = 0) }
        val rows = WidgetAgendaRenderer.rows(WidgetSnapshot(date.toEpochMillis(10), events), WidgetOptions(showOccasions = false))
        assertEquals(200, rows.size)
        assertNull(rows.last().destination.reminderId)
    }
}
