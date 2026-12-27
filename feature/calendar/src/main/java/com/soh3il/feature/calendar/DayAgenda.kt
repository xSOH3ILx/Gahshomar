package com.soh3il.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.CalendarTimeZone
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder
import java.time.LocalTime
import kotlinx.coroutines.delay

internal fun scheduleFor(date: JalaliDate, reminders: List<Reminder>) =
    reminders.filter { it.visibleOn(date) }
        .sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
        .groupBy { it.hour }

private fun clock(hour: Int, minute: Int = 0) =
    "%02d:%02d".format(java.util.Locale.ROOT, hour, minute).toPersianDigits()

@Composable
internal fun DayAgenda(
    date: JalaliDate,
    today: JalaliDate,
    occasions: List<Occasion>,
    reminders: List<Reminder>,
    onDate: (JalaliDate) -> Unit,
    onAdd: (JalaliDate, Int) -> Unit,
    onOpen: (Reminder) -> Unit
) {
    val slots = remember(date, reminders) { scheduleFor(date, reminders) }
    val now by produceState(LocalTime.now(CalendarTimeZone.current), date, today) {
        while (date == today) {
            value = LocalTime.now(CalendarTimeZone.current)
            delay(30_000)
        }
    }
    val colors = MaterialTheme.colorScheme
    val holiday = date.dayOfWeek == 7 || occasions.any { it.isHoliday }
    val label = "${date.day.toPersianDigits()} ${date.monthNameFa} ${date.year.toPersianDigits()}"
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onDate(date.plusDays(-1)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "روز قبل")
            }
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(date.dayOfWeekNameFa + if (date == today) "، امروز" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (holiday) colors.error else colors.onSurfaceVariant)
            }
            TextButton(onClick = { onDate(today) }, enabled = date != today) { Text("امروز") }
            IconButton(onClick = { onDate(date.plusDays(1)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, "روز بعد")
            }
        }
        val count = slots.values.sumOf { it.size }
        Text(
            if (count == 0) "برای ثبت رویداد، ساعت را لمس کنید" else "${count.toPersianDigits()} رویداد در این روز",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
        )
        key(date.toJdn()) {
            val first = if (date == today) now.hour else slots.keys.firstOrNull() ?: 8
            val startIndex = first + slots.filterKeys { it < first }.values.sumOf { it.size }
            val state = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
            LazyColumn(state = state, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                repeat(24) { hour ->
                    item(key = "hour-$hour", contentType = "hour") {
                        val current = date == today && hour == now.hour
                        val time = clock(hour)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .background(if (current) colors.primaryContainer else colors.surface)
                                .clickable(onClickLabel = "ثبت رویداد") { onAdd(date, hour) }
                                .semantics { contentDescription = "افزودن رویداد ساعت $time" }
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val ink = if (current) colors.onPrimaryContainer else colors.onSurfaceVariant
                            Text(time, style = MaterialTheme.typography.titleSmall, color = ink)
                            if (current) Text("اکنون ${clock(hour, now.minute)}", Modifier.padding(start = 16.dp),
                                style = MaterialTheme.typography.labelLarge, color = ink)
                            HorizontalDivider(Modifier.weight(1f).padding(horizontal = 14.dp), color = colors.outlineVariant)
                            Icon(Icons.Default.Add, null, tint = ink)
                        }
                    }
                    items(slots[hour].orEmpty(), key = { it.id }, contentType = { "event" }) { reminder ->
                        Surface(
                            onClick = { onOpen(reminder) },
                            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 4.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = colors.surfaceContainer
                        ) {
                            Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(clock(hour, reminder.minute), color = colors.primary,
                                    style = MaterialTheme.typography.labelLarge)
                                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                    Text(reminder.title, style = MaterialTheme.typography.titleSmall)
                                    if (!reminder.isEnabled) Text("بدون اعلان", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
