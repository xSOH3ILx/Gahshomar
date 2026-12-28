package com.soh3il.feature.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Reminder

// Every day contributes one pinned header and one body. Only browsing has a paging button before them.
internal class AgendaSections(val days: List<AgendaDayItem>, val paged: Boolean) {
    private val firstHeader = if (paged) 1 else 0

    fun headerIndex(date: JalaliDate): Int? =
        days.indexOfFirst { it.date == date }.takeIf { it >= 0 }?.let { firstHeader + it * 2 }

    fun dateAt(index: Int): JalaliDate? =
        days.getOrNull(((index - firstHeader).coerceAtLeast(0) / 2).coerceAtMost(days.lastIndex))?.date
}

@Composable
internal fun AgendaList(
    sections: AgendaSections,
    state: LazyListState,
    onPage: (JalaliDate) -> Unit,
    onOpenDate: (JalaliDate) -> Unit,
    onAdd: (JalaliDate) -> Unit,
    onReminderClick: (Reminder) -> Unit,
    onToggleReminderCountdown: ((Reminder) -> Unit)?,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize().testTag("agenda-list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        if (sections.paged) item(key = "earlier") {
            TextButton(onClick = { onPage(sections.days.first().date.plusDays(-30)) }) { Text("روزهای قبل") }
        }
        sections.days.forEach { day ->
            val jdn = day.date.toJdn()
            stickyHeader(key = jdn, contentType = "date") {
                AgendaDayHeader(day, onOpenDate, onAdd)
            }
            item(key = "events-$jdn", contentType = "events") {
                AgendaDaySection(day, onReminderClick, onToggleReminderCountdown)
                Spacer(Modifier.height(12.dp))
            }
        }
        if (sections.paged) item(key = "later") {
            TextButton(onClick = { onPage(sections.days.last().date.plusDays(1)) }) { Text("روزهای بعد") }
        }
    }
}
