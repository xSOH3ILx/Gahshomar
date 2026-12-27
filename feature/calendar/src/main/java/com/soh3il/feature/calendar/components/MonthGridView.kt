package com.soh3il.feature.calendar.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder

@Composable
fun MonthGridView(
    year: Int,
    month: Int,
    selectedDate: JalaliDate,
    today: JalaliDate,
    reminders: List<Reminder>,
    occasions: List<Occasion>,
    onDateSelected: (JalaliDate) -> Unit
) {
    val counts = androidx.compose.runtime.remember(year, month, reminders) {
        IntArray(JalaliDate.daysInMonth(year, month)) { index ->
            val day = JalaliDate(year, month, index + 1)
            reminders.count { it.visibleOn(day) }
        }
    }
    val firstDayOfMonth = JalaliDate(year, month, 1)
    val startingDayOfWeek = firstDayOfMonth.dayOfWeek // 1=Shanbeh to 7=Jomeh
    val daysInMonth = JalaliDate.getDaysInMonth(year, month)

    val emptySlots = startingDayOfWeek - 1
    val totalCells = emptySlots + daysInMonth
    val rowCount = (totalCells + 6) / 7

    // Keep the grid inside the viewport: landscape and large font scales must leave
    // room for the selected-day details panel instead of clipping lower rows.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        val minimumGridWidth = 48.dp * 7
        val needsHorizontalScroll = maxWidth < minimumGridWidth
        val gridWidth = if (needsHorizontalScroll) minimumGridWidth else maxWidth
        val cellWidth = gridWidth / 7
        val minimumHeight = maxOf(48.dp, 24.dp * LocalDensity.current.fontScale + 16.dp)
        val gridBudget = maxHeight * 0.62f
        val cellHeight = if (rowCount > 0) {
            minOf(cellWidth, gridBudget / rowCount).coerceAtLeast(minimumHeight)
        } else {
            cellWidth
        }

        val gridScrollState = rememberScrollState()
        Column(
            modifier = Modifier.fillMaxWidth()
                .then(if (needsHorizontalScroll) Modifier.horizontalScroll(gridScrollState) else Modifier)
                .width(gridWidth)
        ) {
            WeekdaysRow()
            Column(
                Modifier.fillMaxWidth()
                    .height(minOf(gridBudget, cellHeight * rowCount))
                    .verticalScroll(rememberScrollState())
            ) {
                for (row in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (column in 0 until 7) {
                            val index = row * 7 + column
                            Box(modifier = Modifier.weight(1f)) {
                                if (index in emptySlots until totalCells) {
                                    val dayNumber = (index - emptySlots) + 1
                                    val cellDate = JalaliDate(year, month, dayNumber)
                                    val dateStr = cellDate.format("YYYY-MM-DD")
                                    val isFriday = cellDate.dayOfWeek == 7
                                    val isOfficialHoliday = occasions.any { it.jalaliDate == dateStr && it.isHoliday }
                                    val eventsCount = counts[dayNumber - 1]
                                    DayCell(
                                        dayNumber = dayNumber,
                                        isSelected = cellDate == selectedDate,
                                        isToday = cellDate == today,
                                        isHoliday = isFriday || isOfficialHoliday,
                                        isFriday = isFriday,
                                        isOfficialHoliday = isOfficialHoliday,
                                        hasReminder = eventsCount > 0,
                                        monthName = cellDate.monthNameFa,
                                        eventsCount = eventsCount,
                                        cellHeight = cellHeight,
                                        onClick = { onDateSelected(cellDate) }
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(cellHeight)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
