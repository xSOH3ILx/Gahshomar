package com.soh3il.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DateConverterInputTest {

    @Test
    fun rejectsInvalidJalaliMonthInsteadOfCoercingIt() {
        assertNull(parseJalaliConversion("1404", "13", "1"))
    }

    @Test
    fun rejectsDayBeyondTheMonthLength() {
        assertNull(parseJalaliConversion("1404", "7", "31"))
    }

    @Test
    fun rejectsEmptyFieldsInsteadOfSubstitutingToday() {
        assertNull(parseJalaliConversion("", "1", "1"))
        assertNull(parseJalaliConversion("1404", "", "1"))
        assertNull(parseJalaliConversion("1404", "1", ""))
    }

    @Test
    fun acceptsPersianDigitsAndValidDates() {
        val result = parseJalaliConversion("۱۴۰۴", "۱", "۱")
        assertNotNull(result)
        assertEquals(2025, result!!.gregorian.year)
        assertEquals(3, result.gregorian.monthValue)
        assertEquals(21, result.gregorian.dayOfMonth)
    }

    @Test
    fun rejectsImpossibleGregorianDates() {
        assertNull(parseGregorianConversion("2025", "2", "30"))
        assertNull(parseGregorianConversion("2025", "13", "1"))
    }
}
