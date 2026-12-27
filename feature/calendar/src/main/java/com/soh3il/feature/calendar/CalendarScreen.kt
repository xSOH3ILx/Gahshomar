package com.soh3il.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder
import com.soh3il.feature.calendar.components.CalendarHeader
import com.soh3il.feature.calendar.components.MonthGridView
import com.soh3il.feature.calendar.components.SelectedDayDetails
import com.soh3il.feature.calendar.dialogs.YearMonthPickerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    reminders: List<Reminder> = emptyList(),
    occasions: List<Occasion> = emptyList(),
    additionalOccasions: List<Occasion> = emptyList(),
    onAddReminderClick: (JalaliDate) -> Unit = {},
    onReminderClick: (Reminder) -> Unit = {},
    onToggleReminderCountdown: ((Reminder) -> Unit)? = null,
    birthJdn: Long? = null,
    onSetBirthDate: () -> Unit = {},
    onDisplayedYearChanged: (Int) -> Unit = {},
    onAddAt: (JalaliDate, Int) -> Unit = { date, _ -> onAddReminderClick(date) },
    requestedJdn: Long? = null,
    onNavigationHandled: () -> Unit = {}
) {
    var today by remember { mutableStateOf(JalaliDate.now()) }
    val dateSaver = remember { Saver<JalaliDate, Long>(save = { it.toJdn() }, restore = { JalaliDate.fromJdn(it) }) }
    var displayedDate by rememberSaveable(stateSaver = dateSaver) { mutableStateOf(today) }
    var selectedDate by rememberSaveable(stateSaver = dateSaver) { mutableStateOf(today) }
    var totalDragDistance by remember { mutableFloatStateOf(0f) }
    var viewMode by rememberSaveable { mutableIntStateOf(0) } // Month, day, events
    var showYearMonthPicker by rememberSaveable { mutableStateOf(false) }

    fun selectDisplayedMonth() {
        selectedDate = JalaliDate(displayedDate.year, displayedDate.month, minOf(selectedDate.day, displayedDate.daysInMonth))
    }

    LaunchedEffect(requestedJdn) {
        requestedJdn?.let {
            val requested = JalaliDate.fromJdn(it)
            displayedDate = requested
            selectedDate = requested
            viewMode = 0
            onNavigationHandled()
        }
    }

    LaunchedEffect(displayedDate.year) { onDisplayedYearChanged(displayedDate.year) }

    LaunchedEffect(Unit) {
        while (isActive) {
            val nextToday = JalaliDate.now()
            if (nextToday != today) {
                if (selectedDate == today) selectedDate = nextToday
                if (displayedDate == today) displayedDate = nextToday
                today = nextToday
            }
            delay(30_000L)
        }
    }

    val monthOccasions = remember(displayedDate.year, displayedDate.month, occasions, additionalOccasions) {
        (if (occasions.isNotEmpty()) occasions else IranianHolidays.getOccasionsForMonth(displayedDate.year, displayedDate.month)) +
            additionalOccasions.filter { it.jalaliDate.startsWith("${displayedDate.year}-${displayedDate.month.toString().padStart(2, '0')}-") }
    }

    val selectedDayOccasions = remember(selectedDate, occasions, additionalOccasions) {
        val list = (if (occasions.isNotEmpty()) occasions else IranianHolidays.getOccasionsForMonth(selectedDate.year, selectedDate.month)) +
            additionalOccasions.filter { it.jalaliDate == selectedDate.format("YYYY-MM-DD") }
        list.filter { it.jalaliDate == selectedDate.format("YYYY-MM-DD") }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
            // View mode selector using the expressive segmented control pattern.
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                listOf("تقویم ماهانه", "روزانه", "رویدادها").forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = viewMode == index,
                        onClick = { viewMode = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                        icon = {},
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (viewMode == index) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = viewMode,
                    transitionSpec = {
                        (
                            fadeIn(animationSpec = tween(220)) + slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                initialOffsetY = { it / 12 },
                            )
                        ) togetherWith fadeOut(animationSpec = tween(160))
                    },
                    label = "viewModeTransition",
                ) { mode ->
                    if (mode == 0) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // 1. Month Header (Centered Month, Left=Previous, Right=Next)
                            CalendarHeader(
                                currentDate = displayedDate,
                                onPreviousMonth = { displayedDate = displayedDate.plusMonths(-1); selectDisplayedMonth() },
                                onNextMonth = { displayedDate = displayedDate.plusMonths(1); selectDisplayedMonth() },
                                onTodayClick = {
                                    displayedDate = today
                                    selectedDate = today
                                },
                                onHeaderTitleClick = { showYearMonthPicker = true }
                            )

                            if (showYearMonthPicker) {
                                YearMonthPickerDialog(
                                    currentYear = displayedDate.year,
                                    currentMonth = displayedDate.month,
                                    onDismiss = { showYearMonthPicker = false },
                                    onConfirm = { year, month ->
                                        val maxDays = com.soh3il.core.jalali.JalaliDate.daysInMonth(year, month)
                                        val safeDay = minOf(selectedDate.day, maxDays)
                                        val newDate = com.soh3il.core.jalali.JalaliDate(year, month, safeDay)
                                        displayedDate = newDate
                                        selectedDate = newDate
                                        showYearMonthPicker = false
                                    }
                                )
                            }

                            // 3. Days Grid with Horizontal Swipe gesture
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(displayedDate) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { totalDragDistance = 0f },
                                            onDragEnd = {
                                                val threshold = 40.dp.toPx()
                                                // [LOCKED RULE] DO NOT CHANGE: Swipe gesture mapping strictly locked per user requirement:
                                                // Positive drag (>0) -> plusMonths(1)
                                                // Negative drag (<0) -> plusMonths(-1)
                                                if (totalDragDistance > threshold) {
                                                    displayedDate = displayedDate.plusMonths(1)
                                                    selectDisplayedMonth()
                                                } else if (totalDragDistance < -threshold) {
                                                    displayedDate = displayedDate.plusMonths(-1)
                                                    selectDisplayedMonth()
                                                }
                                            },
                                            onHorizontalDrag = { _, dragAmount ->
                                                totalDragDistance += dragAmount
                                            }
                                        )
                                    }
                            ) {
                                MonthGridView(
                                    year = displayedDate.year,
                                    month = displayedDate.month,
                                    selectedDate = selectedDate,
                                    today = today,
                                    reminders = reminders,
                                    occasions = monthOccasions,
                                    onDateSelected = { selectedDate = it }
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 4. Selected Day Info & Occasions & Reminders
                            SelectedDayDetails(
                                selectedDate = selectedDate,
                                occasions = selectedDayOccasions,
                                reminders = reminders.filter { it.visibleOn(selectedDate) },
                                onReminderClick = onReminderClick,
                                onAddReminderClick = onAddReminderClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else if (mode == 1) {
                        DayAgenda(
                            date = selectedDate,
                            today = today,
                            occasions = selectedDayOccasions,
                            reminders = reminders,
                            onDate = { selectedDate = it; displayedDate = it },
                            onAdd = onAddAt,
                            onOpen = onReminderClick
                        )
                    } else {
                        // Agenda / Events View
                        AgendaView(
                            today = today,
                            reminders = reminders,
                            additionalOccasions = additionalOccasions,
                            onReminderClick = onReminderClick,
                            onToggleReminderCountdown = onToggleReminderCountdown,
                            birthJdn = birthJdn,
                            onSetBirthDate = onSetBirthDate,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
    }
}
