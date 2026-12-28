package com.soh3il.feature.calendar

import com.soh3il.core.designsystem.utils.toEnglishDigits
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.jalali.lastDayOffset
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder

internal fun buildAgendaItems(today: JalaliDate, reminders: List<Reminder>, additionalOccasions: List<Occasion>,
    normalizedQuery: String, selectedCategoryColor: String?, anchor: JalaliDate = today, center: JalaliDate = anchor, checkActive: () -> Unit = {}): List<AgendaDayItem> {
    val list = mutableListOf<AgendaDayItem>()
    val tomorrow = today.plusDays(1)

    val searching = normalizedQuery.isNotEmpty() || selectedCategoryColor != null
    val categoryOnly = selectedCategoryColor != null && normalizedQuery.isEmpty()
    val startOffset = if (searching) -365 else -60
    val endOffset = if (searching) 730 else 60
    val extras = additionalOccasions.groupBy { it.jalaliDate }
    val (single, repeats) = reminders.filter { rem ->
        (selectedCategoryColor == null || rem.colorHex.equals(selectedCategoryColor, true)) &&
            (normalizedQuery.isEmpty() || rem.title.toEnglishDigits().lowercase().contains(normalizedQuery) ||
                rem.description.toEnglishDigits().lowercase().contains(normalizedQuery) ||
                rem.location.toEnglishDigits().lowercase().contains(normalizedQuery))
    }.partition { it.recurrence.type == com.soh3il.core.model.RecurrenceType.NONE && it.lastDayOffset == 0 }
    val indexed = single.groupBy { JalaliDate(it.jalaliYear, it.jalaliMonth, it.jalaliDay) }
    val months = HashMap<Int, Map<String, List<Occasion>>>()
    for (i in startOffset..endOffset) {
        checkActive()
        val date = center.plusDays(i.toLong())
        val dateStr = date.format("YYYY-MM-DD")
        val month = months.getOrPut(date.year * 12 + date.month) {
            IranianHolidays.getOccasionsForMonth(date.year, date.month).groupBy { it.jalaliDate }
        }
        val dayOccasions = (month[dateStr].orEmpty() + extras[dateStr].orEmpty())
            .distinctBy { it.id }.filter {
                normalizedQuery.isEmpty() || it.titleFa.toEnglishDigits().lowercase().contains(normalizedQuery)
            }
        val dayReminders = (indexed[date].orEmpty() + repeats.filter { it.visibleOn(date) })
            .sortedWith(compareBy({ !it.allDay }, { it.hour }, { it.minute }, { it.id }))

        if (dayReminders.isNotEmpty() || (!categoryOnly && dayOccasions.isNotEmpty()) || (!searching && (date == anchor || date.day == 1))) {
            list.add(
                AgendaDayItem(
                    date = date,
                    occasions = dayOccasions,
                    reminders = dayReminders,
                    isToday = date == today,
                    isTomorrow = date == tomorrow
                )
            )
        }
    }
    return list
}
