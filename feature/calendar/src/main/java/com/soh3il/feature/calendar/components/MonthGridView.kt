package com.soh3il.feature.calendar.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
    onLongPress: ((JalaliDate) -> Unit)? = null,
    onDateSelected: (JalaliDate) -> Unit
) {
    val counts = remember(year, month, reminders) {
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

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minimumGridWidth = 48.dp * 7
        val inset = ((maxWidth - minimumGridWidth) / 2).coerceIn(0.dp, 8.dp)
        val gridWidth = maxOf(minimumGridWidth, maxWidth - inset * 2)
        val lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
        val minimumHeight = with(LocalDensity.current) { (lineHeight.toDp() + 18.dp).coerceAtLeast(48.dp) }
        // Fit the last week when it only needs a little more room. Keep the weekday labels
        // and selected-day controls reachable on shorter screens.
        val gridBudget = maxOf(maxHeight * 0.62f, minOf(minimumHeight * rowCount, maxHeight - 144.dp))
        val visibleRows = (gridBudget / minimumHeight).toInt().coerceIn(1, rowCount)
        val cellHeight = minOf(gridWidth / 7, gridBudget / visibleRows).coerceAtLeast(minimumHeight)
        val height = minOf(gridBudget, cellHeight * visibleRows)
        val revealSelection = remember { BringIntoViewRequester() }
        LaunchedEffect(selectedDate, height, maxWidth) {
            if (selectedDate.year == year && selectedDate.month == month) {
                revealSelection.bringIntoView()
            }
        }
        val horizontal = if (gridWidth > maxWidth) {
            val center = with(LocalDensity.current) { ((gridWidth - maxWidth) / 2).roundToPx() }
            Modifier.horizontalScroll(rememberScrollState(initial = center))
        } else Modifier
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = inset).then(horizontal).width(gridWidth)
        ) {
            WeekdaysRow()
            Column(
                Modifier.fillMaxWidth()
                    .height(height)
                    .verticalScroll(rememberScrollState())
            ) {
                for (row in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (column in 0 until 7) {
                            val index = row * 7 + column
                            val isSelected = selectedDate.year == year && selectedDate.month == month &&
                                selectedDate.day == index - emptySlots + 1
                            val reveal = if (isSelected) Modifier.bringIntoViewRequester(revealSelection) else Modifier
                            Box(modifier = Modifier.weight(1f).then(reveal)) {
                                if (index in emptySlots until totalCells) {
                                    val dayNumber = (index - emptySlots) + 1
                                    val cellDate = JalaliDate(year, month, dayNumber)
                                    val dateStr = cellDate.format("YYYY-MM-DD")
                                    val isFriday = cellDate.dayOfWeek == 7
                                    val isOfficialHoliday = occasions.any { it.jalaliDate == dateStr && it.isHoliday }
                                    val eventsCount = counts[dayNumber - 1]
                                    DayCell(
                                        dayNumber = dayNumber,
                                        isSelected = isSelected,
                                        isToday = cellDate == today,
                                        isHoliday = isFriday || isOfficialHoliday,
                                        isFriday = isFriday,
                                        isOfficialHoliday = isOfficialHoliday,
                                        hasReminder = eventsCount > 0,
                                        monthName = cellDate.monthNameFa,
                                        eventsCount = eventsCount,
                                        cellHeight = cellHeight,
                                        onLongClick = onLongPress?.let { add -> { add(cellDate) } },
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
