package com.soh3il.core.jalali

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CalendarTimeZoneTest {

    @Test
    fun preferenceResolvesDeviceAndTehran() {
        assertEquals(CalendarTimeZone.TEHRAN, CalendarTimeZone.resolvePreference("TEHRAN"))
        assertEquals(ZoneId.systemDefault(), CalendarTimeZone.resolvePreference("DEVICE"))
        assertEquals(ZoneId.systemDefault(), CalendarTimeZone.resolvePreference(null))
    }

    @Test
    fun epochConversionUsesTheConfiguredZone() {
        val original = CalendarTimeZone.current
        try {
            CalendarTimeZone.current = CalendarTimeZone.TEHRAN
            val date = JalaliDate(1404, 1, 1)
            val tehran = date.toEpochMillis(9)
            assertEquals(date, JalaliDate.fromEpochMillis(tehran))

            CalendarTimeZone.current = ZoneId.of("UTC")
            val utc = date.toEpochMillis(9)
            assertNotEquals(tehran, utc)
            assertEquals(date, JalaliDate.fromEpochMillis(utc))
        } finally {
            CalendarTimeZone.current = original
        }
    }
}
