package com.soh3il.feature.calendar

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.CalendarTimeZone
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.intervalOn
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal fun scheduleFor(date: JalaliDate, reminders: List<Reminder>) =
    reminders.filter { it.visibleOn(date) }
        .sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
        .groupBy { it.hour }

@Composable
internal fun DayAgenda(
    date: JalaliDate, today: JalaliDate, weekly: Boolean, occasions: List<Occasion>, reminders: List<Reminder>,
    onDate: (JalaliDate) -> Unit, onAdd: (JalaliDate, Int, Int) -> Unit, onOpen: (Reminder) -> Unit
) {
    val metrics = timelineMetrics()
    // At default zoom a quarter-hour slot should fit a single small label.
    val defaultZoom = ((metrics.detailHeight.value + 2f) * 4).coerceIn(80f, 180f)
    var zoom by rememberSaveable(defaultZoom) { mutableFloatStateOf(defaultZoom) }
    var start by rememberSaveable { mutableIntStateOf(-1) }
    var end by rememberSaveable { mutableIntStateOf(0) }
    var list by rememberSaveable { mutableStateOf(false) }
    val now by produceState(LocalTime.now(CalendarTimeZone.current)) {
        while (true) {
            value = LocalTime.now(CalendarTimeZone.current)
            delay(30_000)
        }
    }
    val days = remember(weekly, date) {
        if (weekly) List(7) { date.plusDays(it + 1L - date.dayOfWeek) } else listOf(date)
    }
    val contents = remember(days, reminders) {
        days.associateWith { day ->
            reminders.filter { it.allDay && it.visibleOn(day) } to timeline(day, reminders)
        }
    }
    val events = contents.getValue(date).let { it.first + it.second.map(Block::event) }
    val colors = MaterialTheme.colorScheme
    val holiday = date.dayOfWeek == 7 || occasions.any { it.isHoliday }
    val label = "${date.day.toPersianDigits()} ${date.monthNameFa} ${date.year.toPersianDigits()}"
    val step = if (weekly) 7L else 1L
    val unit = if (weekly) "هفته" else "روز"
    val initial = with(LocalDensity.current) { (zoom.dp * 8).roundToPx() }
    val vertical = rememberScrollState(initial)
    val horizontal = rememberScrollState()
    fun navigate(day: JalaliDate) {
        start = -1
        onDate(day)
    }
    fun scale(factor: Float) {
        val next = (zoom * factor).coerceIn(56f, 180f)
        // Keep the first visible minute fixed while changing scale.
        vertical.dispatchRawDelta(vertical.value * (next / zoom - 1))
        zoom = next
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().pointerInput(date, weekly) {
            var distance = 0f
            detectHorizontalDragGestures(
                onDragStart = { distance = 0f },
                onDragEnd = {
                    if (kotlin.math.abs(distance) > 48.dp.toPx())
                        navigate(date.plusDays(if (distance > 0) step else -step))
                }
            ) { _, delta -> distance += delta }
        }, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { navigate(date.plusDays(-step)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "$unit قبل")
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(date.dayOfWeekNameFa + if (date == today) "، امروز" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (holiday) colors.error else colors.onSurfaceVariant)
            }
            TextButton(onClick = { navigate(today) }, enabled = date != today) { Text("امروز") }
            IconButton(onClick = { navigate(date.plusDays(step)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, "$unit بعد")
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { list = true }) { Text("فهرست (${events.size.toPersianDigits()})") }
            IconButton(onClick = { scale(.8f) }, modifier = Modifier.semantics { contentDescription = "کوچک‌نمایی" }) { Text("−") }
            IconButton(onClick = { scale(1.25f) }, modifier = Modifier.semantics { contentDescription = "بزرگ‌نمایی" }) { Text("+") }
            if (start == -1) Text("ساعت را لمس کنید", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
        }
        val lanes = remember(contents) {
            contents.values.maxOf { (_, blocks) -> blocks.maxOfOrNull { it.lanes } ?: 1 }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Reserve enough room for a start time even when meetings overlap.
            val weekSpace = (maxWidth - metrics.gutter).coerceAtLeast(92.dp)
            val readable = (metrics.startWidth + 18.dp).coerceAtLeast(56.dp) * lanes.coerceAtMost(7)
            val width = if (weekly) maxOf(weekSpace / 7, 92.dp, readable.coerceAtMost(weekSpace)) else maxWidth
            val h = zoom.dp
            val sizePx = with(LocalDensity.current) { width.toPx() }
            LaunchedEffect(days, sizePx) {
                if (weekly) {
                    val left = (days.indexOf(date) * sizePx).roundToInt()
                    val right = left + sizePx.roundToInt()
                    if (left < horizontal.value || right > horizontal.value + horizontal.viewportSize)
                        horizontal.scrollTo(left)
                }
            }
            Column {
                if (weekly) Row {
                    Spacer(Modifier.width(metrics.gutter))
                    Row(Modifier.horizontalScroll(horizontal)) {
                        days.forEach { day ->
                            val count = contents.getValue(day).first.size
                            val friday = day.dayOfWeek == 7
                            val background = when {
                                day != date -> colors.surface
                                friday -> colors.errorContainer
                                else -> colors.secondaryContainer
                            }
                            Surface(
                                onClick = { navigate(day) },
                                modifier = Modifier.width(width).heightIn(min = 48.dp),
                                color = background
                            ) {
                                Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(day.dayOfWeekNameFa, style = MaterialTheme.typography.labelMedium)
                                    Text("${day.month}/${day.day}".toPersianDigits(),
                                        color = if (friday && day != date) colors.error else LocalContentColor.current)
                                    if (count > 0) Text("${count.toPersianDigits()} تمام‌روز", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                val allDay = contents.getValue(date).first
                if (allDay.isNotEmpty() || occasions.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("تمام‌روز  ", style = MaterialTheme.typography.labelMedium)
                        allDay.forEach { event -> TextButton(onClick = { onOpen(event) }) { Text(event.title) } }
                        occasions.forEach { Text(it.titleFa, Modifier.padding(horizontal = 6.dp),
                            color = if (it.isHoliday) colors.error else colors.onSurfaceVariant) }
                    }
                }
                Row(Modifier.weight(1f).pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } > 1) {
                                scale(event.calculateZoom())
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }.verticalScroll(vertical)) {
                    if (weekly) Column(Modifier.width(metrics.gutter)) {
                        repeat(24) { Text(clock(it * 60), Modifier.height(h), style = MaterialTheme.typography.labelMedium) }
                    }
                    Row(if (weekly) Modifier.horizontalScroll(horizontal) else Modifier) {
                        days.forEach { day ->
                            TimelineColumn(day, width, h, weekly, metrics,
                                if (day == today) now.hour * 60 + now.minute else null,
                                contents.getValue(day).second,
                                if (start >= 0 && day == date) Slot(start, end) else null,
                                pick = {
                                    if (date != day) onDate(day)
                                    start = it.start
                                    end = it.end
                                }, create = { onAdd(day, it, 60) }, open = onOpen)
                        }
                    }
                }
            }
        }
        if (start >= 0) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${clock(start)} تا ${clock(end)}", Modifier.weight(1f))
            TextButton(onClick = { start = -1 }) { Text("لغو") }
            Button(onClick = { onAdd(date, start, end - start); start = -1 }) { Text("ثبت بازه") }
        }
    }
    if (list) AlertDialog(onDismissRequest = { list = false }, title = { Text(label) }, text = {
        LazyColumn {
            if (events.isEmpty()) item { Text("رویدادی ثبت نشده است") }
            items(events) { event ->
                Text(event.intervalOn(date).toPersianDigits() + "، " + event.title,
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { list = false; onOpen(event) }.padding(8.dp))
            }
        }
    }, confirmButton = { TextButton(onClick = { list = false }) { Text("بستن") } })
}
