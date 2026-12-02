package com.soh3il.core.jalali

import com.soh3il.core.jalali.engine.civilFromJdn
import com.soh3il.core.jalali.engine.jdnFromCivil
import com.soh3il.core.model.ShortMonthPolicy
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<JalaliDate> {

    init {
        require(year in 1..9999) { "سال خورشیدی باید بین ۱ تا ۹۹۹۹ باشد (مقدار دریافتی: $year)" }
        require(month in 1..12) { "ماه باید بین ۱ تا ۱۲ باشد (مقدار دریافتی: $month)" }
        val maxDays = getDaysInMonth(year, month)
        require(day in 1..maxDays) { "روز ماه $month در سال $year باید بین ۱ تا $maxDays باشد (مقدار دریافتی: $day)" }
    }

    val isLeapYear: Boolean get() = isLeap(year)

    val daysInMonth: Int get() = getDaysInMonth(year, month)

    /**
     * Day of week: 1=Shanbeh, 2=Yekshanbeh, ..., 6=Panjshanbeh, 7=Jomeh
     */
    val dayOfWeek: Int
        get() {
            // Astronomical Julian Day Number to Persian week day (1=Shanbeh ... 7=Jomeh)
            return ((toJdn() + 2) % 7).toInt() + 1
        }

    val dayOfWeekNameFa: String
        get() = when (dayOfWeek) {
            1 -> "شنبه"
            2 -> "یکشنبه"
            3 -> "دوشنبه"
            4 -> "سه‌شنبه"
            5 -> "چهارشنبه"
            6 -> "پنج‌شنبه"
            7 -> "جمعه"
            else -> ""
        }

    val monthNameFa: String
        get() = when (month) {
            1 -> "فروردین"
            2 -> "اردیبهشت"
            3 -> "خرداد"
            4 -> "تیر"
            5 -> "مرداد"
            6 -> "شهریور"
            7 -> "مهر"
            8 -> "آبان"
            9 -> "آذر"
            10 -> "دی"
            11 -> "بهمن"
            12 -> "اسفند"
            else -> ""
        }

    fun toJdn(): Long {
        return JalaliCalendarEngine.toJdn(year, month, day)
    }

    fun toEpochMillis(
        hour: Int = 0,
        minute: Int = 0,
        second: Int = 0,
        zoneId: ZoneId = CalendarTimeZone.current
    ): Long {
        val jdn = toJdn()
        val (gy, gm, gd) = civilFromJdn(jdn)
        val zdt = ZonedDateTime.of(gy, gm, gd, hour, minute, second, 0, zoneId)
        return zdt.toInstant().toEpochMilli()
    }

    fun plusDays(days: Long): JalaliDate {
        val newJdn = toJdn() + days
        return fromJdn(newJdn)
    }

    fun plusMonths(months: Int, policy: ShortMonthPolicy = ShortMonthPolicy.SNAP_TO_LAST_DAY): JalaliDate {
        val totalMonths = (year * 12 + (month - 1)) + months
        val targetYear = totalMonths / 12
        val targetMonth = (totalMonths % 12) + 1
        val maxDays = getDaysInMonth(targetYear, targetMonth)

        val targetDay = if (day > maxDays) {
            when (policy) {
                ShortMonthPolicy.SNAP_TO_LAST_DAY -> maxDays
                ShortMonthPolicy.SKIP_MONTH -> return plusMonths(months + if (months < 0) -1 else 1, policy)
            }
        } else {
            day
        }

        return JalaliDate(targetYear, targetMonth, targetDay)
    }

    fun plusYears(years: Int, policy: ShortMonthPolicy = ShortMonthPolicy.SNAP_TO_LAST_DAY): JalaliDate {
        val targetYear = year + years
        val maxDays = getDaysInMonth(targetYear, month)
        val targetDay = if (day > maxDays) {
            when (policy) {
                ShortMonthPolicy.SNAP_TO_LAST_DAY -> maxDays
                ShortMonthPolicy.SKIP_MONTH -> return plusYears(years + if (years < 0) -1 else 1, policy)
            }
        } else {
            day
        }
        return JalaliDate(targetYear, month, targetDay)
    }

    fun format(pattern: String = "YYYY/MM/DD"): String {
        val y = year.toString().padStart(4, '0')
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        return pattern
            .replace("YYYY", y)
            .replace("MM", m)
            .replace("DD", d)
    }

    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    companion object {
        val TEHRAN_ZONE: ZoneId = CalendarTimeZone.TEHRAN

        fun isLeap(year: Int): Boolean {
            return JalaliCalendarEngine.isLeap(year)
        }

        fun isLeapYear(year: Int): Boolean = isLeap(year)

        fun daysInMonth(year: Int, month: Int): Int = getDaysInMonth(year, month)

        fun getDaysInMonth(year: Int, month: Int): Int =
            JalaliCalendarEngine.daysInMonth(year, month)

        fun fromJdn(jdn: Long): JalaliDate {
            val (y, m, d) = JalaliCalendarEngine.fromJdn(jdn)
            val safeYear = y.coerceIn(1, 9999)
            val safeMonth = m.coerceIn(1, 12)
            val maxDays = getDaysInMonth(safeYear, safeMonth)
            val safeDay = d.coerceIn(1, maxDays)
            return JalaliDate(safeYear, safeMonth, safeDay)
        }

        fun fromEpochMillis(epochMillis: Long, zoneId: ZoneId = CalendarTimeZone.current): JalaliDate {
            val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
            val jdn = jdnFromCivil(zdt.year, zdt.monthValue, zdt.dayOfMonth)
            return fromJdn(jdn)
        }

        fun now(zoneId: ZoneId = CalendarTimeZone.current): JalaliDate {
            return fromEpochMillis(System.currentTimeMillis(), zoneId)
        }
    }
}
