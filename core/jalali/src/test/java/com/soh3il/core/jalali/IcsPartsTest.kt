package com.soh3il.core.jalali

import com.soh3il.core.model.Reminder
import org.junit.Assert.*
import org.junit.Test

class IcsPartsTest {
    private val r = Reminder(title = "نمونه", jalaliYear = 1405, jalaliMonth = 1, jalaliDay = 1,
        hour = 9, minute = 0, showCountdown = true)
    private fun parse(text: String) = IcsParser.importFromIcsStream(text.byteInputStream(), strict = true)

    @Test fun splitAtEventLimitWithoutLoss() {
        val rows = List(5001) { r.copy(title = it.toString()) }
        val parts = IcsExporter.exportParts(rows).map(::parse).toList()
        assertEquals(listOf(5000, 1), parts.map { it.size })
        assertEquals(rows, parts.flatten())
    }

    @Test fun invalidTimeIsRejected() {
        val text = IcsExporter.exportToIcsString(listOf(r))
        assertThrows(IllegalArgumentException::class.java) { parse(text.replace("T090000", "T256100")) }
    }
}
