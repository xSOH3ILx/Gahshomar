package com.soh3il.core.jalali

import java.time.ZoneId

/**
 * Zone used to turn Jalali dates into instants and back.
 *
 * Defaults to the device zone so reminders fire at the user's local wall clock.
 * Users who want the official Iranian date can pin Tehran in settings.
 */
object CalendarTimeZone {
    val TEHRAN: ZoneId = ZoneId.of("Asia/Tehran")

    @Volatile
    var current: ZoneId = ZoneId.systemDefault()

    fun resolvePreference(value: String?): ZoneId =
        if (value.equals("TEHRAN", ignoreCase = true)) TEHRAN else ZoneId.systemDefault()
}
