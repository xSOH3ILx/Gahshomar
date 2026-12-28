package com.soh3il.feature.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soh3il.core.designsystem.utils.toEnglishDigits
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder
import com.soh3il.feature.calendar.components.CalendarSearchBar
import com.soh3il.feature.calendar.components.EventCountdownItem
import com.soh3il.feature.calendar.components.EventCountdownsCard
import com.soh3il.feature.calendar.components.computeEventCountdowns
import com.soh3il.feature.calendar.dialogs.YearMonthPickerDialog
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged

data class AgendaDayItem(
    val date: JalaliDate,
    val occasions: List<Occasion>,
    val reminders: List<Reminder>,
    val isToday: Boolean,
    val isTomorrow: Boolean
)

@Composable
fun AgendaView(
    today: JalaliDate,
    reminders: List<Reminder>,
    onReminderClick: (Reminder) -> Unit,
    modifier: Modifier = Modifier,
    deviceRows: @Composable (JalaliDate, Boolean) -> List<Reminder> = { _, _ -> emptyList() },
    anchor: JalaliDate = today,
    onAnchor: (JalaliDate) -> Unit = {},
    onOpenDate: (JalaliDate) -> Unit = {},
    onAdd: (JalaliDate) -> Unit = {},
    additionalOccasions: List<Occasion> = emptyList(),
    onToggleReminderCountdown: ((Reminder) -> Unit)? = null,
    birthJdn: Long? = null,
    onSetBirthDate: (() -> Unit)? = null,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryColor by rememberSaveable { mutableStateOf<String?>(null) }

    val normalizedQuery = remember(searchQuery) {
        searchQuery.trim().toEnglishDigits().lowercase()
    }

    val selectableReminders = remember(reminders) { reminders.filter { it.isEnabled } }
    val category = selectedCategoryColor
    var center by rememberSaveable(anchor.toJdn()) { mutableLongStateOf(anchor.toJdn()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf(false) }
    val searching = normalizedQuery.isNotBlank() || category != null
    val currentCenter = if (searching) anchor else JalaliDate.fromJdn(center)
    val external = deviceRows(currentCenter, searching)
    val result by key(anchor, normalizedQuery, category) {
        produceState<Pair<List<AgendaDayItem>, List<EventCountdownItem>>?>(
            null, today, reminders, external, additionalOccasions, currentCenter
        ) {
            if (normalizedQuery.isNotEmpty()) delay(200)
            value = withContext(Dispatchers.Default) {
                val rows = buildAgendaItems(today, reminders + external, additionalOccasions, normalizedQuery, category, anchor, currentCenter) { ensureActive() }
                val countdowns = computeEventCountdowns(today, reminders.filter {
                    (category == null || it.colorHex.equals(category, true)) &&
                        (normalizedQuery.isEmpty() || it.title.toEnglishDigits().lowercase().contains(normalizedQuery) ||
                            it.description.toEnglishDigits().lowercase().contains(normalizedQuery) ||
                            it.location.toEnglishDigits().lowercase().contains(normalizedQuery))
                })
                rows to countdowns
            }
        }
    }
    val agendaItems = result?.first.orEmpty()
    val countdownItems = result?.second.orEmpty()

    var filtersVisible by rememberSaveable { mutableStateOf(true) }
    val focus = LocalFocusManager.current
    val chipScroll = rememberScrollState()
    fun showFilters(show: Boolean) {
        if (filtersVisible == show) return
        if (!show) focus.clearFocus()
        filtersVisible = show
    }
    val scroll = rememberAgendaScroll(::showFilters)

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = filtersVisible,
            enter = expandVertically(expandFrom = Alignment.Top),
            exit = shrinkVertically(shrinkTowards = Alignment.Top)
        ) {
            CalendarSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                selectedCategoryColor = selectedCategoryColor,
                onCategorySelected = { selectedCategoryColor = it },
                chipScroll = chipScroll
            )
        }
        val sections = remember(agendaItems, searching) { AgendaSections(agendaItems, paged = !searching) }
        val browse = key(anchor.toJdn()) { rememberLazyListState() }
        val state = if (searching) key(normalizedQuery, category) { rememberLazyListState() } else browse
        var positioned by rememberSaveable(anchor.toJdn()) { mutableStateOf(false) }
        val first by remember(state, sections, anchor) {
            derivedStateOf { sections.dateAt(state.firstVisibleItemIndex) ?: anchor }
        }
        LaunchedEffect(agendaItems, anchor, searching, positioned) {
            if (searching || agendaItems.isEmpty()) return@LaunchedEffect
            if (!positioned) {
                val index = sections.headerIndex(anchor) ?: return@LaunchedEffect
                browse.scrollToItem(index)
                positioned = true
            }
            snapshotFlow { browse.isScrollInProgress to first.toJdn() }.distinctUntilChanged().collect { (moving, jdn) ->
                if (moving && kotlin.math.abs(jdn - center) >= 38) center = jdn
            }
        }
        fun jump(date: JalaliDate) {
            positioned = false
            center = date.toJdn()
            searchQuery = ""
            selectedCategoryColor = null
            onAnchor(date)
        }
        AgendaToolbar(
            date = first, filtersVisible = filtersVisible,
            activeFilters = listOfNotNull(normalizedQuery.takeIf { it.isNotEmpty() }, category).size,
            countdownsVisible = expanded,
            onToggleFilters = { showFilters(!filtersVisible) },
            onPickMonth = { picker = true },
            onToday = { jump(today) },
            onToggleCountdowns = { expanded = !expanded }
        )
        if (picker) YearMonthPickerDialog(
            currentYear = first.year, currentMonth = first.month,
            onDismiss = { picker = false }, onConfirm = { year, month ->
                picker = false
                jump(JalaliDate(year, month, 1))
            }
        )
        if (!IranianHolidays.hasOfficialLunarHolidays(first.year)) Text(
            if (IranianHolidays.hasLunarData(first.year)) "تعطیلات قمری این سال برآوردی است"
            else "تعطیلات قمری این سال ثبت نشده است",
            modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error
        )
        if (expanded) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
            item { EventCountdownsCard(today, countdownItems, selectableReminders, onReminderClick,
                onToggleReminderCountdown = onToggleReminderCountdown) }
            if (onSetBirthDate != null && !searching) item {
                AgeCountdownCard(
                    state = remember(today, birthJdn, reminders) { computeAgeCountdown(today, birthJdn, reminders) },
                    onSetBirth = onSetBirthDate, modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (result == null) {
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (agendaItems.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.AutoMirrored.Filled.EventNote,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (normalizedQuery.isNotEmpty() || selectedCategoryColor != null)
                            "هیچ نتیجه‌ای مطابق با فیلتر یا جستجو یافت نشد"
                        else
                            "هیچ رویداد یا یادآوری برای روزهای آینده ثبت نشده است",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            AgendaList(
                sections = sections,
                state = state,
                onPage = ::jump,
                onOpenDate = onOpenDate,
                onAdd = onAdd,
                onReminderClick = onReminderClick,
                onToggleReminderCountdown = onToggleReminderCountdown,
                modifier = Modifier.nestedScroll(scroll)
            )
        }
    }
}
