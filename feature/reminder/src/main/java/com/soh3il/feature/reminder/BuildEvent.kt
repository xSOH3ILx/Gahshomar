package com.soh3il.feature.reminder

import com.soh3il.core.model.*

internal fun ReminderDraftState.buildEvent(existingReminder: Reminder?): Reminder {
    val preList = alerts(existingReminder)

    return Reminder(
        id = existingReminder?.id ?: 0L,
        title = title.trim(),
        description = description.trim(),
        jalaliYear = selectedDate.year,
        jalaliMonth = selectedDate.month,
        jalaliDay = selectedDate.day,
        hour = if (allDay) 9 else selectedHour,
        minute = if (allDay) 0 else selectedMinute,
        durationMinutes = if (allDay) fullDays * 1440 else duration,
        location = location.trim(), allDay = allDay,
        recurrence = RecurrenceRule(
            type = recurrenceType,
            interval = recurrenceInterval.coerceAtLeast(1),
            dayOfMonth = if (recurrenceType == RecurrenceType.MONTHLY_JALALI) selectedDate.day else null,
            daysOfWeek = existingReminder
                ?.takeIf {
                    recurrenceType == RecurrenceType.WEEKLY &&
                        it.recurrence.type == RecurrenceType.WEEKLY
                }
                ?.recurrence
                ?.daysOfWeek
                ?: emptySet(),
            weekStart = existingReminder?.recurrence?.weekStart?.takeIf { recurrenceType == RecurrenceType.WEEKLY },
            shortMonthPolicy = if (recurrenceType == RecurrenceType.MONTHLY_GREGORIAN || recurrenceType == RecurrenceType.YEARLY_GREGORIAN) {
                ShortMonthPolicy.SKIP_MONTH
            } else existingReminder?.recurrence?.shortMonthPolicy ?: ShortMonthPolicy.SNAP_TO_LAST_DAY
        ),
        preReminders = preList,
        isEnabled = reminderEnabled,
        showCountdown = showCountdown,
        colorHex = selectedColorHex
    )
}
