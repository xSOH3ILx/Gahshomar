package com.soh3il.calendar

import android.content.Context
import android.widget.Toast
import com.soh3il.calendar.integrations.DeviceEvents
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.DeviceOccurrence
import com.soh3il.core.model.Reminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class EditorTarget(
    val date: Long,
    val start: Int? = null,
    val duration: Int = 60,
    val allDay: Boolean = false,
    val id: Long? = null
) : java.io.Serializable {
    companion object {
        fun quick(now: Long = System.currentTimeMillis()): EditorTarget {
            val time = java.time.Instant.ofEpochMilli(now).atZone(com.soh3il.core.jalali.CalendarTimeZone.current)
            val minute = time.hour * 60 + (time.minute / 30 + 1) * 30
            return EditorTarget(JalaliDate.fromEpochMillis(now).toJdn() + minute / 1440, minute % 1440)
        }

        fun forReminder(r: Reminder) = EditorTarget(
            JalaliDate(r.jalaliYear, r.jalaliMonth, r.jalaliDay).toJdn(), id = r.id
        )
    }
}

internal fun openDeviceEntry(context: Context, ref: DeviceOccurrence) {
    try { context.startActivity(DeviceEvents.view(ref)) }
    catch (_: RuntimeException) {
        Toast.makeText(context, "تقویم گوشی در دسترس نیست", Toast.LENGTH_LONG).show()
    }
}

internal suspend fun toggleCountdown(context: Context, db: Soh3ilDatabase, reminder: Reminder) {
    try {
        withContext(Dispatchers.IO) {
            ReminderMutations.setCountdown(context, db, reminder.id, !reminder.showCountdown)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        Toast.makeText(context, "تغییر وضعیت شمارش معکوس انجام نشد", Toast.LENGTH_SHORT).show()
    }
}

internal suspend fun openWidgetDevice(context: Context, date: JalaliDate, ref: DeviceOccurrence) {
    // MainActivity is exported. Re-resolve the instance from the selected calendars first.
    val match = withContext(Dispatchers.IO) {
        try {
            DeviceEvents.read(context, date, 1, emptySet()).firstOrNull { it.device == ref }?.device
        } catch (_: RuntimeException) { null }
    }
    if (match != null) openDeviceEntry(context, match)
    else Toast.makeText(context, "رویداد گوشی دیگر در دسترس نیست", Toast.LENGTH_SHORT).show()
}
