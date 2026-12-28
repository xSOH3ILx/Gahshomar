package com.soh3il.calendar.integrations

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract as Contract
import android.provider.CalendarContract.Instances
import androidx.core.content.ContextCompat
import com.soh3il.core.jalali.*
import com.soh3il.core.model.DeviceOccurrence
import com.soh3il.core.model.Reminder
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

internal object DeviceEvents {
    fun prefs(context: Context) = context.getSharedPreferences("calendar_sources", Context.MODE_PRIVATE)
    fun ids(context: Context) = prefs(context).getStringSet("visible", emptySet()).orEmpty().toSet()
    fun allowed(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
        PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): Map<String, String> {
        if (!allowed(context)) return emptyMap()
        return buildMap {
            context.contentResolver.query(Contract.Calendars.CONTENT_URI, arrayOf(
                Contract.Calendars._ID, Contract.Calendars.CALENDAR_DISPLAY_NAME, Contract.Calendars.ACCOUNT_NAME
            ), "visible=1", null, null)?.use {
                while (it.moveToNext()) put(it.getString(0), listOfNotNull(it.getString(1), it.getString(2))
                    .distinct().joinToString(" · "))
            }
        }
    }

    private val marker = Regex("""\[SOH3IL_REMINDER:(\d+)]""")
    fun read(context: Context, start: JalaliDate, days: Int, local: Set<Long>): List<Reminder> {
        val ids = ids(context)
        if (ids.isEmpty() || !allowed(context)) return emptyList()
        val from = start.plusDays(-1).toEpochMillis(0)
        val until = start.plusDays(days + 1L).toEpochMillis(0)
        val uri = Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, from)
            ContentUris.appendId(this, until)
        }.build()
        val columns = arrayOf(Instances.EVENT_ID, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
            Instances.TITLE, Instances.DESCRIPTION, Instances.EVENT_LOCATION, Instances.DISPLAY_COLOR)
        val where = "${Instances.VISIBLE}=1 AND ${Instances.CALENDAR_ID} IN (${ids.joinToString { "?" }})"
        val seen = hashSetOf<Pair<Long,Long>>()
        return buildList {
            context.contentResolver.query(uri, columns, where, ids.toTypedArray(), Instances.BEGIN + " ASC")?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val begin = cursor.getLong(1)
                    val end = cursor.getLong(2)
                    if (end < begin || !seen.add(id to begin)) continue
                    val description = cursor.getString(5).orEmpty()
                    val original = marker.find(description)?.groupValues?.get(1)?.toLongOrNull()
                    if (original != null && original in local) continue
                    val all = cursor.getInt(3) != 0
                    val zone = if (all) ZoneOffset.UTC else CalendarTimeZone.current
                    val date = JalaliDate.fromEpochMillis(begin, zone)
                    val time = Instant.ofEpochMilli(begin).atZone(zone)
                    val duration = java.time.Duration.between(time.toLocalDateTime(),
                        Instant.ofEpochMilli(end).atZone(zone).toLocalDateTime()).toMinutes()
                    add(Reminder(
                        id = -1L - size, title = cursor.getString(4)?.ifBlank { null } ?: "بدون عنوان",
                        description = description, location = cursor.getString(6).orEmpty(),
                        jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day,
                        hour = time.hour, minute = time.minute, allDay = all,
                        durationMinutes = duration.coerceIn(if (all) 1440L else 1L, Int.MAX_VALUE.toLong()).toInt(),
                        colorHex = "#%06X".format(Locale.ROOT, cursor.getInt(7) and 0xffffff),
                        device = DeviceOccurrence(id, begin, end)
                    ))
                }
            }
        }
    }

    fun insert(event: Reminder): Intent {
        val start = JalaliDate(event.jalaliYear, event.jalaliMonth, event.jalaliDay)
        val zone = if (event.allDay) ZoneOffset.UTC else CalendarTimeZone.current
        val begin = start.toEpochMillis(event.startMinute / 60, event.startMinute % 60, 0, zone)
        val end = endTime(begin, event)
        return Intent(Intent.ACTION_INSERT, Contract.Events.CONTENT_URI).apply {
            putExtra(Contract.Events.TITLE, event.title)
            putExtra(Contract.Events.DESCRIPTION, event.description)
            putExtra(Contract.Events.EVENT_LOCATION, event.location)
            putExtra(Contract.EXTRA_EVENT_ALL_DAY, event.allDay)
            putExtra(Contract.EXTRA_EVENT_BEGIN_TIME, begin)
            putExtra(Contract.EXTRA_EVENT_END_TIME, end)
            event.toDeviceCalendarRrule()?.let { putExtra(Contract.Events.RRULE, it) }
        }
    }

    fun endTime(begin: Long, event: Reminder): Long {
        val zone = if (event.allDay) ZoneOffset.UTC else CalendarTimeZone.current
        val length = event.durationMinutes.takeIf { it > 0 } ?: if (event.allDay) 1440 else 60
        return Instant.ofEpochMilli(begin).atZone(zone).toLocalDateTime().plusMinutes(length.toLong())
            .atZone(zone).toInstant().toEpochMilli()
    }

    fun view(ref: DeviceOccurrence) = Intent(Intent.ACTION_VIEW,
        ContentUris.withAppendedId(Contract.Events.CONTENT_URI, ref.eventId))
        .putExtra(Contract.EXTRA_EVENT_BEGIN_TIME, ref.begin)
        .putExtra(Contract.EXTRA_EVENT_END_TIME, ref.end)
}
