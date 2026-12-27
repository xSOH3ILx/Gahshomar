package com.soh3il.feature.calendar

import com.soh3il.core.jalali.JalaliDate
import org.junit.Assert.*
import org.junit.Test

class AgendaItemsTest {
    @Test fun everyOccasionBelongsToTheDateOfItsAgendaRow() {
        val items = buildAgendaItems(JalaliDate(1405, 1, 1), emptyList(), emptyList(), "", null)
        assertTrue(items.isNotEmpty())
        items.forEach { row -> row.occasions.forEach { occasion ->
            assertEquals(row.date.format("YYYY-MM-DD"), occasion.jalaliDate)
        } }
    }
    @Test fun searchingForAnOccasionDoesNotRepeatItOnOtherDaysOfItsMonth() {
        val items = buildAgendaItems(JalaliDate(1405, 1, 1), emptyList(), emptyList(), "نوروز", null)
        assertTrue(items.isNotEmpty())
        assertTrue(items.all { row -> row.occasions.all { it.jalaliDate == row.date.format("YYYY-MM-DD") } })
    }

    @Test fun categoryOnlyFilterDoesNotListOccasionOnlyDays() {
        val items = buildAgendaItems(JalaliDate(1405, 1, 1), emptyList(), emptyList(), "", "#2563EB")
        assertTrue(items.isEmpty())
    }

    @Test fun categoryOnlyFilterKeepsOnlyMatchingReminderDays() {
        val today = JalaliDate(1405, 1, 1)
        val work = com.soh3il.core.model.Reminder(
            id = 1, title = "کاری", jalaliYear = 1405, jalaliMonth = 1, jalaliDay = 1,
            hour = 9, minute = 0, colorHex = "#2563EB"
        )
        val personal = com.soh3il.core.model.Reminder(
            id = 2, title = "شخصی", jalaliYear = 1405, jalaliMonth = 1, jalaliDay = 1,
            hour = 10, minute = 0, colorHex = "#10B981"
        )

        val items = buildAgendaItems(today, listOf(work, personal), emptyList(), "", "#2563EB")

        assertTrue(items.isNotEmpty())
        assertTrue(items.all { row -> row.reminders.isNotEmpty() })
        assertTrue(items.flatMap { it.reminders }.all { it.colorHex == "#2563EB" })
    }

    @Test fun matchingDailyAndSingleRowsAreMergedAndOrdered() {
        val today = JalaliDate(1405, 1, 1)
        val r = com.soh3il.core.model.Reminder(title="کار ۲", jalaliYear=1405, jalaliMonth=1, jalaliDay=1, hour=9, minute=0)
        val daily = r.copy(hour=8, recurrence=com.soh3il.core.model.RecurrenceRule(com.soh3il.core.model.RecurrenceType.DAILY))
        val days = buildAgendaItems(today, listOf(r, daily, r.copy(title="دیگر")), emptyList(), "2", r.colorHex)
        assertEquals(listOf(daily, r), days.first { it.isToday }.reminders)
        assertEquals(listOf(daily), days.first { it.isTomorrow }.reminders)
    }

    @Test fun hourlyAgendaGroupsByMinuteAndKeepsRecurringOccurrences() {
        val date = JalaliDate(1406, 1, 1)
        val r = com.soh3il.core.model.Reminder(id = 1, title = "اول", jalaliYear = 1406, jalaliMonth = 1,
            jalaliDay = 1, hour = 0, minute = 45)
        val daily = r.copy(id = 2, minute = 15, recurrence = com.soh3il.core.model.RecurrenceRule(
            com.soh3il.core.model.RecurrenceType.DAILY))
        val last = r.copy(id = 3, hour = 23, minute = 59, isEnabled = false)
        val events = listOf(r, daily, last)
        assertEquals(listOf(daily, r), scheduleFor(date, events)[0])
        assertEquals(listOf(last), scheduleFor(date, events)[23])
        assertEquals(mapOf(0 to listOf(daily)), scheduleFor(date.plusDays(1), events))
    }
}
