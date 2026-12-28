package com.soh3il.calendar.widget

import com.soh3il.core.jalali.*
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder

internal data class WidgetOccurrence(val reminder: Reminder, val date: JalaliDate, val origin: JalaliDate) {
    val minute = if (origin == date) reminder.startMinute else 0
    fun upcoming(now: Long): Boolean {
        if (reminder.allDay) return true
        val begin = origin.toEpochMillis(reminder.hour, reminder.minute)
        if (begin >= now) return true
        val end = reminder.startMinute.toLong() + reminder.durationMinutes
        if (origin.toJdn() + end / 1440 > date.toJdn()) return true
        return date.toEpochMillis((end % 1440 / 60).toInt(), (end % 60).toInt()) > now
    }

    fun label(options: WidgetOptions): String {
        val title = if (options.hideTitles) "رویداد" else reminder.title.take(100)
        val time = if (date == origin || reminder.allDay) reminder.intervalLabel() else reminder.intervalOn(date)
        return "${time.toPersianDigits()}  $title"
    }

    fun destination() = WidgetDestination(date, reminderId = reminder.id.takeIf { it > 0 }, device = reminder.device)
}

class WidgetSnapshot(val now: Long, val reminders: List<Reminder>) {
    val today: JalaliDate = JalaliDate.fromEpochMillis(now)
    private val occasionCache = mutableMapOf<Pair<Int, Int>, Map<String, List<Occasion>>>()
    private val occurrenceCache = mutableMapOf<Pair<Long, Int>, List<WidgetOccurrence>>()

    fun occasions(date: JalaliDate): List<Occasion> = occasionCache.getOrPut(date.year to date.month) {
        IranianHolidays.getOccasionsForMonth(date.year, date.month).groupBy { it.jalaliDate }
    }[date.format("YYYY-MM-DD")].orEmpty()

    internal fun occurrences(start: JalaliDate, days: Int): List<WidgetOccurrence> =
        occurrenceCache.getOrPut(start.toJdn() to days) {
            require(days in 1..366)
            buildList<WidgetOccurrence> {
                repeat(days) { offset ->
                    val date = start.plusDays(offset.toLong())
                    reminders.forEach { reminder ->
                        if (!reminder.isEnabled && reminder.durationMinutes == 0) return@forEach
                        val begins = reminder.startsOn(date)
                        if (!begins || !reminder.allDay) {
                            reminder.continuationOn(date)?.let { add(WidgetOccurrence(reminder, date, it)) }
                        }
                        if (begins) add(WidgetOccurrence(reminder, date, date))
                    }
                }
            }.sortedWith(compareBy({ it.date }, { !it.reminder.allDay }, { it.minute }, { it.reminder.id }))
        }

    internal fun nextToday(): WidgetOccurrence? = occurrences(today, 1).firstOrNull { it.upcoming(now) }

    companion object {
        fun preview(): WidgetSnapshot {
            val today = JalaliDate.now()
            return WidgetSnapshot(today.toEpochMillis(8), listOf(Reminder(
                id = 1, title = "یادآور نمونه", jalaliYear = today.year, jalaliMonth = today.month,
                jalaliDay = today.day, hour = 12, minute = 30
            )))
        }
    }
}
