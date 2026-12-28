package com.soh3il.core.jalali

import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder

val Reminder.startMinute: Int get() = if (allDay) 0 else hour * 60 + minute
val Reminder.lastDayOffset: Int get() = ((startMinute + durationMinutes.coerceAtLeast(1).toLong() - 1) / 1440).toInt()

// A zero duration is a legacy alarm. Muting a calendar event only silences its alarm.
fun Reminder.startsOn(date: JalaliDate): Boolean {
    if (recurrence.type == RecurrenceType.NONE)
        return jalaliYear == date.year && jalaliMonth == date.month && jalaliDay == date.day
    return if (isEnabled) matchesDate(date) else durationMinutes > 0 && copy(isEnabled = true).matchesDate(date)
}

fun Reminder.visibleOn(date: JalaliDate): Boolean = startsOn(date) || continuationOn(date) != null

/** The most recent earlier occurrence still occupying this date, including an overnight recurrence. */
fun Reminder.continuationOn(date: JalaliDate): JalaliDate? {
    if (lastDayOffset == 0) return null
    val base = JalaliDate(jalaliYear, jalaliMonth, jalaliDay)
    if (date <= base) return null
    val days = minOf(lastDayOffset.toLong(), date.toJdn() - base.toJdn())
    if (recurrence.type == RecurrenceType.NONE) return base.takeIf { date.toJdn() - it.toJdn() <= days }
    if (!isEnabled && durationMinutes == 0) return null
    val active = if (isEnabled) this else copy(isEnabled = true)
    // Binary search the last matching day without scanning arbitrarily long imported spans.
    var lo = 1L
    var hi = days
    var found: JalaliDate? = null
    while (lo <= hi) {
        val mid = (lo + hi) / 2
        val from = date.plusDays(-mid)
        val candidate = JalaliRecurrenceEngine.calculateNextTrigger(active, from.toEpochMillis(0) - 1)
        if (candidate == null || candidate >= date.toEpochMillis(0)) lo = mid + 1
        else {
            found = JalaliDate.fromEpochMillis(candidate)
            hi = mid - 1
        }
    }
    return found
}

fun Reminder.intervalLabel(): String {
    if (allDay) return "تمام‌روز"
    fun time(m: Int) = "%02d:%02d".format(java.util.Locale.ROOT, m / 60, m % 60)
    if (durationMinutes == 0) return time(startMinute)
    val end = startMinute.toLong() + durationMinutes
    return time(startMinute) + " تا " + time((end % 1440).toInt()) +
        when (val days = end / 1440) {
            0L -> ""
            1L -> " فردا"
            else -> " ($days روز بعد)"
        }
}

/** Display the part continuing into the selected day without shifting the series anchor. */
fun Reminder.intervalOn(date: JalaliDate, includeHour: Boolean = false): String {
    if (allDay) return intervalLabel()
    if (lastDayOffset == 0 || startsOn(date)) return (if (includeHour) "ساعت " else "") + intervalLabel()
    val origin = continuationOn(date) ?: return intervalLabel()
    val end = startMinute + durationMinutes.toLong() - (date.toJdn() - origin.toJdn()) * 1440
    return if (end >= 1440) "ادامه از ${origin.format()}"
    else "ادامه تا " + "%02d:%02d".format(java.util.Locale.ROOT, end / 60, end % 60)
}
