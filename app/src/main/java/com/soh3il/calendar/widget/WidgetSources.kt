package com.soh3il.calendar.widget

import android.content.Context
import com.soh3il.calendar.integrations.DeviceEvents
import com.soh3il.core.jalali.JalaliDate

/** Scoped to one refresh. Never put device entries in the shared local snapshot. */
internal class WidgetSources(private val context: Context, private val local: WidgetSnapshot) {
    private val cache = mutableMapOf<JalaliDate, WidgetSnapshot>()
    private val localIds by lazy { local.reminders.mapTo(hashSetOf()) { it.id } }

    fun snapshot(kind: WidgetKind, options: WidgetOptions): WidgetSnapshot {
        if (!options.showReminders || !options.includeDevice) return local
        val month = options.monthJdn?.takeIf { kind == WidgetKind.MONTH }?.let(JalaliDate::fromJdn)
        val start = if (month == null || month.year == local.today.year && month.month == local.today.month) {
            JalaliDate(local.today.year, local.today.month, 1).plusDays(-6)
        } else JalaliDate(month.year, month.month, 1)
        return cache.getOrPut(start) {
            val events = try { DeviceEvents.read(context, start, 52, localIds) }
            catch (_: RuntimeException) { emptyList() }
            if (events.isEmpty()) local else WidgetSnapshot(local.now, local.reminders + events)
        }
    }
}
