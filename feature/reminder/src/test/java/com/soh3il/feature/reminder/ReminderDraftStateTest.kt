package com.soh3il.feature.reminder

import androidx.compose.runtime.saveable.SaverScope
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.PreReminder
import com.soh3il.core.model.PreReminderUnit
import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder
import org.junit.Assert.*
import org.junit.Test

class ReminderDraftStateTest {
    @Test fun timedAndAllDayEventDraftsKeepInclusiveEndAndMultipleAlerts() {
        val date = JalaliDate(1403, 12, 30)
        val draft = ReminderDraftState(date, null, initialHour = 23, initialMinute = 30)
        assertFalse(draft.setEnd(date, 30))
        assertEquals(date.plusDays(1), draft.endDate)
        assertTrue(draft.setEnd(date.plusDays(1), 45))
        assertEquals(75, draft.duration)
        draft.allDay = true
        draft.additional = listOf(10, 30)
        draft.location = "خانه"
        assertTrue(draft.setEnd(date.plusDays(1), 0))
        val scope = object : SaverScope { override fun canBeSaved(value: Any) = true }
        val saved = with(ReminderDraftState.Saver) { scope.save(draft) }!!
        val event = ReminderDraftState.Saver.restore(saved)!!.buildEvent(null)
        assertEquals(2880, event.durationMinutes)
        assertTrue(event.allDay)
        assertEquals("خانه", event.location)
        assertEquals(listOf(10L,30L), event.preReminders.map { it.toMinutes() })
    }

    @Test fun agendaTimeFollowsTheClockUntilTheUserChoosesNotificationMode() {
        val date = JalaliDate(1405, 8, 24)
        val now = date.toEpochMillis(10, 15)
        val draft = ReminderDraftState(date, null, initialHour = 10)
        draft.chooseTime(10, 10, now)
        assertFalse(draft.reminderEnabled)
        draft.chooseTime(10, 20, now)
        assertTrue(draft.reminderEnabled)
        draft.chooseNotification(false)
        val scope = object : SaverScope { override fun canBeSaved(value: Any) = true }
        val saved = with(ReminderDraftState.Saver) { scope.save(draft) }!!
        val restored = ReminderDraftState.Saver.restore(saved)!!
        assertEquals(date, restored.selectedDate)
        assertEquals(20, restored.selectedMinute)
        restored.chooseTime(10, 30, now)
        assertFalse(restored.reminderEnabled)
    }

    @Test fun changingOnlyTheTitlePreservesAllImportedPreReminders() {
        val original = Reminder(id = 2, title = "fixture", jalaliYear = 1405, jalaliMonth = 8,
            jalaliDay = 24, hour = 9, minute = 0, preReminders = listOf(
                PreReminder(15, PreReminderUnit.MINUTES), PreReminder(2, PreReminderUnit.HOURS), PreReminder(1, PreReminderUnit.DAYS)))
        val draft = ReminderDraftState(JalaliDate(1405, 8, 24), original)
        draft.title = "updated"
        assertEquals(original.preReminders, draft.preRemindersForSave(original))
        val scope = object : SaverScope { override fun canBeSaved(value: Any) = true }
        val saved = with(ReminderDraftState.Saver) { scope.save(draft) }!!
        val restored = ReminderDraftState.Saver.restore(saved)!!
        assertEquals(original.preReminders, restored.preRemindersForSave(original))
        restored.selectedPreReminderMinutes = 30
        assertEquals(listOf(PreReminder(30, PreReminderUnit.MINUTES)), restored.preRemindersForSave(original))
        restored.selectedPreReminderMinutes = null
        assertEquals(emptyList<PreReminder>(), restored.preRemindersForSave(original))
    }

    @Test fun editingKeepsTheStoredDateInsteadOfTheDefaultDate() {
        val reminder = Reminder(id = 17, title = "ویرایش", jalaliYear = 1403, jalaliMonth = 12, jalaliDay = 30, hour = 10, minute = 0)
        val draft = ReminderDraftState(JalaliDate(1405, 8, 23), reminder)
        assertEquals(JalaliDate(1403, 12, 30), draft.selectedDate)
    }

    @Test fun dateTimeTextAndCustomRecurrenceSurviveSaving() {
        val draft = ReminderDraftState(JalaliDate(1403, 12, 30), null).apply {
            title = "پیش‌نویس"
            description = "یادداشت\nچندخطی"
            selectedHour = 23
            selectedMinute = 59
            recurrenceType = RecurrenceType.YEARLY_GREGORIAN
            recurrenceInterval = 4
            customPreReminder = PreReminder(17, PreReminderUnit.HOURS)
            isCustomPreReminderSelected = true
            recurrenceExpanded = true
            preReminderExpanded = true
        }
        val scope = object : SaverScope { override fun canBeSaved(value: Any) = true }
        val saved = with(ReminderDraftState.Saver) { scope.save(draft) }!!
        val restored = ReminderDraftState.Saver.restore(saved)!!
        assertEquals(draft.selectedDate, restored.selectedDate)
        assertEquals("پیش‌نویس", restored.title)
        assertEquals("یادداشت\nچندخطی", restored.description)
        assertEquals(23, restored.selectedHour)
        assertEquals(59, restored.selectedMinute)
        assertEquals(RecurrenceType.YEARLY_GREGORIAN, restored.recurrenceType)
        assertEquals(4, restored.recurrenceInterval)
        assertEquals(PreReminder(17, PreReminderUnit.HOURS), restored.customPreReminder)
        assertTrue(restored.isCustomPreReminderSelected)
        assertTrue(restored.recurrenceExpanded)
        assertTrue(restored.preReminderExpanded)
        assertNull(restored.selectedPreReminderMinutes)
    }

    @Test fun newReminderUsesDefaultPreReminderWhenProvided() {
        val draft = ReminderDraftState(JalaliDate(1405, 8, 23), null, defaultPreReminderMinutes = 15)
        assertEquals(15, draft.selectedPreReminderMinutes)

        val draftNone = ReminderDraftState(JalaliDate(1405, 8, 23), null, defaultPreReminderMinutes = -1)
        assertNull(draftNone.selectedPreReminderMinutes)
    }

    @Test fun settingsDefaultsUseRealPresetsAndEventTimeMeansNoPreReminder() {
        val five = ReminderDraftState(JalaliDate(1405, 8, 23), null, defaultPreReminderMinutes = 5)
        assertEquals(5, five.selectedPreReminderMinutes)
        assertEquals(listOf(PreReminder(5, PreReminderUnit.MINUTES)), five.preRemindersForSave(null))

        val ten = ReminderDraftState(JalaliDate(1405, 8, 23), null, defaultPreReminderMinutes = 10)
        assertEquals(10, ten.selectedPreReminderMinutes)
        assertEquals(listOf(PreReminder(10, PreReminderUnit.MINUTES)), ten.preRemindersForSave(null))

        val atEvent = ReminderDraftState(JalaliDate(1405, 8, 23), null, defaultPreReminderMinutes = 0)
        assertNull(atEvent.selectedPreReminderMinutes)
        assertEquals(emptyList<PreReminder>(), atEvent.preRemindersForSave(null))
    }

    @Test fun storedZeroOffsetPreReminderIsIgnored() {
        val reminder = Reminder(
            id = 12, title = "zero", jalaliYear = 1405, jalaliMonth = 8, jalaliDay = 23,
            hour = 12, minute = 0, preReminders = listOf(PreReminder(0, PreReminderUnit.MINUTES))
        )
        val draft = ReminderDraftState(JalaliDate(1405, 8, 23), reminder)
        assertNull(draft.customPreReminder)
        assertNull(draft.selectedPreReminderMinutes)
        assertEquals(emptyList<PreReminder>(), draft.preRemindersForSave(reminder))
    }

    @Test fun existingReminderPreservesOwnPreReminderRegardlessOfDefault() {
        val reminder = Reminder(
            id = 10, title = "test", jalaliYear = 1405, jalaliMonth = 8, jalaliDay = 23,
            hour = 12, minute = 0, preReminders = listOf(PreReminder(30, PreReminderUnit.MINUTES))
        )
        val draft = ReminderDraftState(JalaliDate(1405, 8, 23), reminder, defaultPreReminderMinutes = 60)
        assertEquals(30, draft.selectedPreReminderMinutes)
    }

    @Test fun showCountdownFlagInitializesAndSurvivesSaver() {
        val newDraft = ReminderDraftState(JalaliDate(1405, 8, 23), null)
        assertFalse(newDraft.showCountdown)

        val existing = Reminder(
            id = 11, title = "کنفرانس", jalaliYear = 1405, jalaliMonth = 9, jalaliDay = 1,
            hour = 10, minute = 0, showCountdown = true
        )
        val editDraft = ReminderDraftState(JalaliDate(1405, 8, 23), existing)
        assertTrue(editDraft.showCountdown)

        val scope = object : SaverScope { override fun canBeSaved(value: Any) = true }
        val saved = with(ReminderDraftState.Saver) { scope.save(editDraft) }!!
        val restored = ReminderDraftState.Saver.restore(saved)!!
        assertTrue(restored.showCountdown)
    }
}
