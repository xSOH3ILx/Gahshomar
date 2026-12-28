package com.soh3il.feature.reminder

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.mapSaver
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.PreReminder
import com.soh3il.core.model.PreReminderUnit
import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder

private val PRESET_PRE_REMINDER_MINUTES = listOf(5, 10, 15, 30, 60, 1440, 2880)

internal class ReminderDraftState(
    initialDate: JalaliDate,
    existingReminder: Reminder?,
    defaultPreReminderMinutes: Int? = null,
    initialHour: Int? = null,
    initialMinute: Int = 0,
    initialDuration: Int = 60,
    initialAllDay: Boolean = false
) {
    private val initialPreMinutes = existingReminder?.preReminders?.firstOrNull()?.toMinutes()?.toInt()
    var selectedDate by mutableStateOf(existingReminder?.let { JalaliDate(it.jalaliYear, it.jalaliMonth, it.jalaliDay) } ?: initialDate)
    var title by mutableStateOf(existingReminder?.title ?: "")
    var description by mutableStateOf(existingReminder?.description ?: "")
    var reminderEnabled by mutableStateOf(
        existingReminder?.isEnabled ?: (initialHour == null || initialDate.toEpochMillis(initialHour, initialMinute) > System.currentTimeMillis())
    )
    private var followSlotTime = existingReminder == null && initialHour != null

    fun chooseNotification(enabled: Boolean) {
        followSlotTime = false
        reminderEnabled = enabled
    }

    fun chooseTime(hour: Int, minute: Int, now: Long = System.currentTimeMillis()) {
        invalidEnd = false
        selectedHour = hour
        selectedMinute = minute
        if (followSlotTime) reminderEnabled = selectedDate.toEpochMillis(if (allDay) 9 else hour, if (allDay) 0 else minute) > now
    }

    var showCountdown by mutableStateOf(existingReminder?.showCountdown ?: false)
    var selectedHour by mutableIntStateOf(existingReminder?.hour ?: initialHour ?: 9)
    var selectedMinute by mutableIntStateOf(existingReminder?.minute ?: initialMinute)
    var invalidEnd by mutableStateOf(false)
    var allDay by mutableStateOf(existingReminder?.allDay ?: initialAllDay)
    var location by mutableStateOf(existingReminder?.location.orEmpty())
    var duration by mutableIntStateOf(existingReminder?.durationMinutes ?: initialDuration)
    var fullDays by mutableIntStateOf(if (allDay) (duration / 1440).coerceAtLeast(1) else 1)
    var details by mutableStateOf(false)
    var additional by mutableStateOf(existingReminder?.preReminders?.drop(1).orEmpty().map { it.toMinutes().toInt() })
    val startMinutes get() = selectedHour * 60 + selectedMinute
    val endMinutes get() = ((startMinutes.toLong() + duration) % 1440).toInt()
    val endDate get() = selectedDate.plusDays(if (allDay) fullDays - 1L else Math.floorDiv(startMinutes.toLong() + duration, 1440L))
    fun setEnd(date: JalaliDate, minute: Int): Boolean {
        val days = date.toJdn() - selectedDate.toJdn()
        val value = if (allDay) (days + 1) * 1440L else days * 1440 + minute - startMinutes
        invalidEnd = value !in 1..Int.MAX_VALUE.toLong()
        if (invalidEnd) return false
        if (allDay) fullDays = (days + 1).toInt() else duration = value.toInt()
        return true
    }
    fun alerts(existing: Reminder?): List<PreReminder> {
        val first = preRemindersForSave(existing).take(1)
        return (first + additional.map { PreReminder(it, PreReminderUnit.MINUTES) })
            .filter { it.toMinutes() > 0 }.distinctBy { it.toMinutes() }
    }
    var selectedColorHex by mutableStateOf(existingReminder?.colorHex ?: "#2563EB")
    var editingField by mutableStateOf("")
    var recurrenceType by mutableStateOf(existingReminder?.recurrence?.type ?: RecurrenceType.NONE)
    var recurrenceInterval by mutableIntStateOf(existingReminder?.recurrence?.interval ?: 1)
    var showCustomRecurrenceDialog by mutableStateOf(false)
    var recurrenceExpanded by mutableStateOf(false)
    var selectedPreReminderMinutes by mutableStateOf(
        initialPreMinutes?.takeIf { it in PRESET_PRE_REMINDER_MINUTES }
            ?: (if (existingReminder == null && (defaultPreReminderMinutes ?: -1) > 0) defaultPreReminderMinutes else null)
    )
    var customPreReminder by mutableStateOf(
        existingReminder?.preReminders?.firstOrNull()?.takeIf {
            it.toMinutes() > 0 && it.toMinutes().toInt() !in PRESET_PRE_REMINDER_MINUTES
        }
    )
    var isCustomPreReminderSelected by mutableStateOf(customPreReminder != null)
    var showCustomPreReminderDialog by mutableStateOf(false)
    var preReminderExpanded by mutableStateOf(false)
    var showDeleteConfirmDialog by mutableStateOf(false)

    fun preRemindersForSave(existingReminder: Reminder?): List<PreReminder> {
        val selected = when {
            isCustomPreReminderSelected && customPreReminder != null && customPreReminder!!.toMinutes() > 0 -> {
                listOf(customPreReminder!!)
            }
            selectedPreReminderMinutes != null && selectedPreReminderMinutes!! > 0 -> {
                val mins = selectedPreReminderMinutes!!
                when {
                    mins % 1440 == 0 -> listOf(PreReminder(mins / 1440, PreReminderUnit.DAYS))
                    mins % 60 == 0 -> listOf(PreReminder(mins / 60, PreReminderUnit.HOURS))
                    else -> listOf(PreReminder(mins, PreReminderUnit.MINUTES))
                }
            }
            else -> emptyList()
        }
        val original = existingReminder?.preReminders.orEmpty()
        return if (original.isNotEmpty() && selected.singleOrNull()?.toMinutes() == original.first().toMinutes()) {
            original
        } else {
            selected
        }
    }

    companion object {
        val Saver = mapSaver<ReminderDraftState>(
            save = {
                mapOf(
                    "selectedDate" to it.selectedDate.toJdn(), "invalidEnd" to it.invalidEnd,
                    "allDay" to it.allDay, "duration" to it.duration, "location" to it.location,
                    "details" to it.details, "fullDays" to it.fullDays, "more" to it.additional.toIntArray(),
                    "title" to it.title,
                    "description" to it.description,
                    "reminderEnabled" to it.reminderEnabled,
                    "followSlotTime" to it.followSlotTime,
                    "showCountdown" to it.showCountdown,
                    "selectedHour" to it.selectedHour,
                    "selectedMinute" to it.selectedMinute,
                    "selectedColorHex" to it.selectedColorHex,
                    "editingField" to it.editingField,
                    "recurrenceType" to it.recurrenceType.name,
                    "recurrenceInterval" to it.recurrenceInterval,
                    "showCustomRecurrenceDialog" to it.showCustomRecurrenceDialog,
                    "recurrenceExpanded" to it.recurrenceExpanded,
                    "selectedPreReminderMinutes" to it.selectedPreReminderMinutes,
                    "customPreReminder" to it.customPreReminder?.let { pre -> "${pre.value}|${pre.unit.name}" },
                    "isCustomPreReminderSelected" to it.isCustomPreReminderSelected,
                    "showCustomPreReminderDialog" to it.showCustomPreReminderDialog,
                    "preReminderExpanded" to it.preReminderExpanded,
                    "showDeleteConfirmDialog" to it.showDeleteConfirmDialog
                )
            },
            restore = { values ->
                @Suppress("UNCHECKED_CAST")
                ReminderDraftState(
                    JalaliDate.fromJdn((values["selectedDate"] as? Long) ?: JalaliDate.now().toJdn()),
                    null
                ).apply {
                    selectedDate = JalaliDate.fromJdn((values["selectedDate"] as? Long) ?: JalaliDate.now().toJdn())
                    invalidEnd = values["invalidEnd"] as? Boolean ?: false
                    allDay = values["allDay"] as? Boolean ?: false
                    duration = values["duration"] as? Int ?: 0
                    fullDays = values["fullDays"] as? Int ?: 1
                    location = values["location"] as? String ?: ""
                    details = values["details"] as? Boolean ?: false
                    additional = (values["more"] as? IntArray)?.toList().orEmpty()
                    title = values["title"] as? String ?: ""
                    description = values["description"] as? String ?: ""
                    reminderEnabled = values["reminderEnabled"] as? Boolean ?: true
                    followSlotTime = values["followSlotTime"] as? Boolean ?: false
                    showCountdown = values["showCountdown"] as? Boolean ?: false
                    selectedHour = values["selectedHour"] as? Int ?: 9
                    selectedMinute = values["selectedMinute"] as? Int ?: 0
                    selectedColorHex = values["selectedColorHex"] as? String ?: "#2563EB"
                    editingField = values["editingField"] as? String ?: ""
                    recurrenceType = (values["recurrenceType"] as? String)
                        ?.let { runCatching { RecurrenceType.valueOf(it) }.getOrNull() } ?: RecurrenceType.NONE
                    recurrenceInterval = values["recurrenceInterval"] as? Int ?: 1
                    showCustomRecurrenceDialog = values["showCustomRecurrenceDialog"] as? Boolean ?: false
                    recurrenceExpanded = values["recurrenceExpanded"] as? Boolean ?: false
                    selectedPreReminderMinutes = values["selectedPreReminderMinutes"] as Int?
                    customPreReminder = (values["customPreReminder"] as String?)
                        ?.split('|')
                        ?.takeIf { it.size == 2 && it[0].toIntOrNull() != null }
                        ?.let { PreReminder(it[0].toInt(), runCatching { PreReminderUnit.valueOf(it[1]) }.getOrDefault(PreReminderUnit.MINUTES)) }
                    isCustomPreReminderSelected = values["isCustomPreReminderSelected"] as? Boolean ?: (customPreReminder != null)
                    showCustomPreReminderDialog = values["showCustomPreReminderDialog"] as? Boolean ?: false
                    preReminderExpanded = values["preReminderExpanded"] as? Boolean ?: false
                    showDeleteConfirmDialog = values["showDeleteConfirmDialog"] as? Boolean ?: false
                }
            }
        )
    }
}
