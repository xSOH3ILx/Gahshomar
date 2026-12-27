package com.soh3il.feature.calendar

import com.soh3il.core.designsystem.utils.toEnglishDigits
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder

internal fun buildAgendaItems(today: JalaliDate, reminders: List<Reminder>, additionalOccasions: List<Occasion>,
    normalizedQuery: String, selectedCategoryColor: String?, checkActive: () -> Unit = {}): List<AgendaDayItem> {
    val list = mutableListOf<AgendaDayItem>()
    val tomorrow = today.plusDays(1)

    val searching = normalizedQuery.isNotEmpty() || selectedCategoryColor != null
    val categoryOnly = selectedCategoryColor != null && normalizedQuery.isEmpty()
    val startOffset = if (searching) -365 else 0
    val endOffset = if (searching) 730 else 45
    val extras = additionalOccasions.groupBy { it.jalaliDate }
    val (single, repeats) = reminders.filter { rem ->
        (selectedCategoryColor == null || rem.colorHex.equals(selectedCategoryColor, true)) &&
            (normalizedQuery.isEmpty() || rem.title.toEnglishDigits().lowercase().contains(normalizedQuery) ||
                rem.description.toEnglishDigits().lowercase().contains(normalizedQuery))
    }.partition { it.recurrence.type == com.soh3il.core.model.RecurrenceType.NONE }
    val indexed = single.groupBy { JalaliDate(it.jalaliYear, it.jalaliMonth, it.jalaliDay) }
    val months = HashMap<Int, Map<String, List<Occasion>>>()
    for (i in startOffset..endOffset) {
        checkActive()
        val date = today.plusDays(i.toLong())
        val dateStr = date.format("YYYY-MM-DD")
        val month = months.getOrPut(date.year * 12 + date.month) {
            IranianHolidays.getOccasionsForMonth(date.year, date.month).groupBy { it.jalaliDate }
        }
        val dayOccasions = (month[dateStr].orEmpty() + extras[dateStr].orEmpty())
            .distinctBy { it.id }.filter {
                normalizedQuery.isEmpty() || it.titleFa.toEnglishDigits().lowercase().contains(normalizedQuery)
            }
        val dayReminders = (indexed[date].orEmpty() + repeats.filter { it.visibleOn(date) })
            .sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))

        // Only show days that have reminders, occasions, or (if no search) are today/tomorrow
        if (dayReminders.isNotEmpty() || (!categoryOnly && dayOccasions.isNotEmpty()) || (!searching && i in 0..2)) {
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
