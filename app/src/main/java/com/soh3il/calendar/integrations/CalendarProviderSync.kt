package com.soh3il.calendar.integrations

import android.annotation.SuppressLint
import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.CalendarTimeZone
import com.soh3il.core.jalali.JalaliRecurrenceEngine
import com.soh3il.core.jalali.toDeviceCalendarRrule
import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

object CalendarProviderSync {
    suspend fun syncReminders(context: Context, reminders: List<Reminder>, destination: Long? = null): Result<Int> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext Result.failure(SecurityException("مجوز تقویم صادر نشده است"))
        }

        try {
            // Validate the whole selection before writing any event.
            val export = reminders.filter { it.id > 0 && (it.isEnabled || it.durationMinutes > 0) }.map { reminder ->
                val rule = reminder.toDeviceCalendarRrule()
                val zone = if (reminder.allDay) java.time.ZoneOffset.UTC else CalendarTimeZone.current
                val anchor = JalaliDate(reminder.jalaliYear, reminder.jalaliMonth, reminder.jalaliDay)
                    .toEpochMillis(if (reminder.allDay) 0 else reminder.hour, if (reminder.allDay) 0 else reminder.minute, 0, zone)
                val start = if (reminder.recurrence.type == RecurrenceType.WEEKLY) {
                    requireNotNull(JalaliRecurrenceEngine.calculateNextTrigger(reminder.copy(isEnabled = true, hour = if (reminder.allDay) 0 else reminder.hour), anchor - 1L, zone)) {
                        "قاعدهٔ تکرار هفتگی تاریخ معتبری ندارد"
                    }
                } else anchor
                Triple(reminder, rule, start)
            }
            val calendarId = findWritableCalendarId(context, destination) ?:
                return@withContext Result.failure(IllegalStateException("تقویم قابل ویرایش پیدا نشد"))
            var synced = 0
            export.forEach { (reminder, rrule, start) ->
                val marker = "[SOH3IL_REMINDER:${reminder.id}]"
                val values = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calendarId)
                    put(CalendarContract.Events.TITLE, reminder.title)
                    put(CalendarContract.Events.DESCRIPTION, "${reminder.description}\n$marker")
                    put(CalendarContract.Events.DTSTART, start)
                    put(CalendarContract.Events.EVENT_LOCATION, reminder.location)
                    put(CalendarContract.Events.ALL_DAY, if (reminder.allDay) 1 else 0)
                    put(CalendarContract.Events.EVENT_TIMEZONE, if (reminder.allDay) "UTC" else CalendarTimeZone.current.id)
                    if (rrule == null) {
                        put(CalendarContract.Events.DTEND, DeviceEvents.endTime(start, reminder))
                        putNull(CalendarContract.Events.RRULE)
                        putNull(CalendarContract.Events.DURATION)
                    } else {
                        put(CalendarContract.Events.RRULE, rrule)
                        put(CalendarContract.Events.DURATION, when {
                            reminder.allDay -> "P${reminder.durationMinutes / 1440}D"
                            reminder.durationMinutes == 0 -> "PT1H"
                            else -> "PT${reminder.durationMinutes}M"
                        })
                        putNull(CalendarContract.Events.DTEND)
                    }
                }

                val existingId = findEventId(context, calendarId, marker)
                val uri = if (existingId != null) {
                    val updated = context.contentResolver.update(
                        CalendarContract.Events.CONTENT_URI,
                        values,
                        "${CalendarContract.Events._ID} = ? AND ${CalendarContract.Events.CALENDAR_ID} = ?",
                        arrayOf(existingId.toString(), calendarId.toString())
                    )
                    if (updated != 1) throw IOException("رویداد تقویم به‌روزرسانی نشد؛ دوباره تلاش کنید.")
                    CalendarContract.Events.CONTENT_URI.buildUpon().appendPath(existingId.toString()).build()
                } else {
                    context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                }
                if (uri == null) throw IOException("رویداد در تقویم دستگاه ثبت نشد؛ دوباره تلاش کنید.")
                synced++
            }
            Result.success(synced)
        } catch (error: SecurityException) {
            Result.failure(SecurityException("دسترسی به تقویم قطع شده است؛ مجوز آن را در تنظیمات گوشی بررسی کنید.", error))
        } catch (error: IllegalArgumentException) {
            Result.failure(error)
        } catch (error: IOException) {
            Result.failure(error)
        }
    }

    @SuppressLint("Recycle")
    internal fun findWritableCalendarId(context: Context, destination: Long? = null): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            "${CalendarContract.Calendars.VISIBLE} = 1 AND ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            "${CalendarContract.Calendars._ID} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                if (destination == null || destination == id) return id
            }
        }
        return null
    }

    internal data class Destination(val id: Long, val name: String)

    internal fun destinations(context: Context): List<Destination> {
        val columns = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME)
        return context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI, columns,
            "${CalendarContract.Calendars.VISIBLE} = 1 AND ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), columns[1]
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Destination(cursor.getLong(0), listOfNotNull(cursor.getString(1), cursor.getString(2))
                        .distinct().joinToString(" — ")))
                }
            }
        }.orEmpty()
    }

    @SuppressLint("Recycle")
    private fun findEventId(context: Context, calendarId: Long, marker: String): Long? {
        val cursor = context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            arrayOf(CalendarContract.Events._ID, CalendarContract.Events.DESCRIPTION),
            "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DESCRIPTION} LIKE ?",
            arrayOf(calendarId.toString(), "%$marker%"),
            null
        ) ?: throw IOException("خواندن رویدادهای تقویم دستگاه ممکن نشد؛ دوباره تلاش کنید.")
        var match: Long? = null
        cursor.use {
            while (it.moveToNext()) {
                val description = it.getString(1).orEmpty()
                if (marker in description) {
                    // A marker found mid-description means the user edited the note:
                    // never overwrite it or insert a duplicate beside it.
                    if (description.substringAfterLast('\n') != marker) {
                        throw IOException("نشانگر یادآور در تقویم دستکاری شده است؛ رویداد را دستی بررسی کنید.")
                    }
                    if (match != null) throw IOException("چند رویداد با نشانگر یکسان وجود دارد؛ تقویم دستگاه را بررسی کنید.")
                    match = it.getLong(0)
                }
            }
        }
        return match
    }
}
