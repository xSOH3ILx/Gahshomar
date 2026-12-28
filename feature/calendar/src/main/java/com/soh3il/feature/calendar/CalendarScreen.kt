package com.soh3il.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.CalendarMode
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder
import com.soh3il.feature.calendar.components.CalendarHeader
import com.soh3il.feature.calendar.components.MonthGridView
import com.soh3il.feature.calendar.components.SelectedDayDetails
import com.soh3il.feature.calendar.dialogs.YearMonthPickerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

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
    onAddAt: (JalaliDate, Int, Int) -> Unit = { date, _, _ -> onAddReminderClick(date) },
    onAllDay: (JalaliDate) -> Unit = onAddReminderClick,
    deviceRows: @Composable (JalaliDate, Boolean) -> List<Reminder> = { _, _ -> emptyList() },
    requestedJdn: Long? = null,
    onNavigationHandled: () -> Unit = {},
    initialMode: CalendarMode = CalendarMode.MONTH,
    onModeSelected: (CalendarMode) -> Unit = {}
) {
    var today by remember { mutableStateOf(JalaliDate.now()) }
    val dateSaver = remember { Saver<JalaliDate, Long>(save = { it.toJdn() }, restore = { JalaliDate.fromJdn(it) }) }
    var displayedDate by rememberSaveable(stateSaver = dateSaver) { mutableStateOf(today) }
    var selectedDate by rememberSaveable(stateSaver = dateSaver) { mutableStateOf(today) }
    var totalDragDistance by remember { mutableFloatStateOf(0f) }
    var viewMode by rememberSaveable { mutableStateOf(initialMode) }
    var showYearMonthPicker by rememberSaveable { mutableStateOf(false) }

    fun selectMode(mode: CalendarMode) {
        viewMode = mode
        onModeSelected(mode)
    }

    fun selectDisplayedMonth() {
        selectedDate = JalaliDate(displayedDate.year, displayedDate.month, minOf(selectedDate.day, displayedDate.daysInMonth))
    }

    LaunchedEffect(requestedJdn) {
        requestedJdn?.let {
            val requested = JalaliDate.fromJdn(it)
            displayedDate = requested
            selectedDate = requested
            // A widget or shortcut opens its date without replacing the preferred view.
            viewMode = CalendarMode.MONTH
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

    val external = if (viewMode == CalendarMode.AGENDA) emptyList() else deviceRows(selectedDate, false)
    val combined = remember(reminders, external) { reminders + external }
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
            CalendarModeSelector(viewMode, ::selectMode)

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = viewMode,
                    // Day and week share the selected time range, zoom and scroll position.
                    contentKey = { if (it == CalendarMode.WEEK) CalendarMode.DAY else it },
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
                    if (mode == CalendarMode.MONTH) {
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
                                    reminders = combined,
                                    occasions = monthOccasions,
                                    onLongPress = { selectedDate = it; onAllDay(it) },
                                    onDateSelected = { selectedDate = it }
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 4. Selected Day Info & Occasions & Reminders
                            SelectedDayDetails(
                                selectedDate = selectedDate,
                                occasions = selectedDayOccasions,
                                reminders = combined.filter { it.visibleOn(selectedDate) },
                                onReminderClick = onReminderClick,
                                onAddReminderClick = onAddReminderClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else if (mode == CalendarMode.DAY || mode == CalendarMode.WEEK) {
                        DayAgenda(
                            weekly = mode == CalendarMode.WEEK,
                            date = selectedDate,
                            today = today,
                            occasions = selectedDayOccasions,
                            reminders = combined,
                            onDate = { selectedDate = it; displayedDate = it },
                            onAdd = onAddAt,
                            onOpen = onReminderClick
                        )
                    } else {
                        // Agenda / Events View
                        AgendaView(
                            deviceRows = deviceRows,
                            anchor = selectedDate,
                            onAnchor = { selectedDate = it; displayedDate = it },
                            onOpenDate = { selectedDate = it; displayedDate = it; selectMode(CalendarMode.DAY) },
                            onAdd = onAddReminderClick,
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
