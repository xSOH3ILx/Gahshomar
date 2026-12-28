package com.soh3il.feature.calendar

import com.soh3il.core.jalali.JalaliDate
import org.junit.Assert.*
import org.junit.Test

class AgendaItemsTest {
    @Test fun agendaCentersOnSelectionAndExtendsAcrossNowruz() {
        val today = JalaliDate(1404, 6, 1)
        val day = JalaliDate(1405, 1, 15)
        val rows = buildAgendaItems(today, emptyList(), emptyList(), "", null, day)
        assertTrue(rows.any { it.date == day && !it.isToday })
        assertTrue(rows.any { it.date.year == 1404 })
        assertTrue(rows.any { it.date.month == 2 && it.date.day == 1 })
        assertEquals(rows.size, rows.map { it.date }.distinct().size)
        assertTrue(rows.zipWithNext().all { (a,b) -> a.date.toJdn() < b.date.toJdn() })
    }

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

    @Test fun overlappingBlocksReleaseLanesAndClipAtMidnight() {
        val date = JalaliDate(1406, 1, 1)
        val a = com.soh3il.core.model.Reminder(id = 1, title = "الف", jalaliYear = 1406, jalaliMonth = 1,
            jalaliDay = 1, hour = 10, minute = 15, durationMinutes = 75)
        val rows = listOf(a, a.copy(id = 2, minute = 30, durationMinutes = 30),
            a.copy(id = 3, hour = 11, minute = 0, durationMinutes = 30), a.copy(id = 4, hour = 11, minute = 30),
            a.copy(id = 5, allDay = true, durationMinutes = 1440),
            a.copy(id = 6, hour = 23, minute = 30, durationMinutes = 60, isEnabled = false))
        val blocks = timeline(date, rows)
        assertEquals(listOf(2, 2, 2, 1, 1), blocks.map { it.lanes })
        assertEquals(listOf(0, 1, 1, 0, 0), blocks.map { it.lane })
        assertEquals(Slot(1410, 1440), blocks.last().time)
        assertEquals(Slot(0, 30), timeline(date.plusDays(1), rows).single().time)
    }

    @Test fun slotDragSnapsAndKeepsMinimumLengthInsideDay() {
        val initial = Slot(600, 660)
        assertEquals(Slot(615, 690), initial.drag(13f, -1).drag(31f, 1))
        assertEquals(Slot(0, 60), initial.drag(-800f, 0))
        assertEquals(Slot(1380, 1440), initial.drag(1000f, 0))
        assertEquals(Slot(645, 660), initial.drag(90f, -1))
        assertEquals(Slot(600, 615), initial.drag(-90f, 1))
    }

    @Test fun dailyOvernightSeriesShowsBothSegments() {
        val date = JalaliDate(1406, 1, 1)
        val event = com.soh3il.core.model.Reminder(id = 1, title = "شب", jalaliYear = 1406, jalaliMonth = 1,
            jalaliDay = 1, hour = 23, minute = 30, durationMinutes = 60, isEnabled = false,
            recurrence = com.soh3il.core.model.RecurrenceRule(com.soh3il.core.model.RecurrenceType.DAILY))
        assertEquals(listOf(Slot(0, 30), Slot(1410, 1440)), timeline(date.plusDays(3), listOf(event)).map { it.time })
    }

    @Test fun denseWindowsKeepSameRowsAcrossBothScrollDirections() {
        val today = JalaliDate(1405, 6, 15)
        val data = List(5000) { index ->
            val day = today.plusDays((index % 181 - 90).toLong())
            com.soh3il.core.model.Reminder(id = index + 1L, title = "جلسه", jalaliYear = day.year,
                jalaliMonth = day.month, jalaliDay = day.day, hour = index % 20, minute = index % 60,
                durationMinutes = 90)
        }
        fun window(offset: Long): List<AgendaDayItem> {
            val before = System.nanoTime()
            val rows = buildAgendaItems(today, data, emptyList(), "", null, today, today.plusDays(offset))
            println("Agenda 5000 rows, offset $offset, build microseconds ${(System.nanoTime() - before) / 1000}")
            return rows
        }
        val initial = window(0)
        for (next in listOf(window(-38), window(38))) {
            val shared = initial.map { it.date }.intersect(next.map { it.date }.toSet())
            assertEquals(83, shared.size)
            assertEquals(initial.filter { it.date in shared }, next.filter { it.date in shared })
        }
    }
}
