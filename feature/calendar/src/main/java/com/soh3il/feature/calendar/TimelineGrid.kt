package com.soh3il.feature.calendar

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.*
import com.soh3il.core.model.Reminder

internal fun clock(minutes: Int) =
    "%02d:%02d".format(java.util.Locale.ROOT, minutes / 60, minutes % 60).toPersianDigits()

internal data class TimelineMetrics(
    val gutter: Dp, val startWidth: Dp, val intervalWidth: Dp,
    val titleHeight: Dp, val detailHeight: Dp
)

@Composable
internal fun timelineMetrics(): TimelineMetrics {
    val measure = rememberTextMeasurer()
    val type = MaterialTheme.typography
    val time = "۰۸:۵۸"
    val title = measure.measure(time, type.labelLarge).size
    val start = measure.measure(time, type.labelSmall).size
    val interval = measure.measure("$time تا $time", type.labelSmall).size
    return with(LocalDensity.current) {
        TimelineMetrics(
            (title.width.toDp() + 12.dp).coerceAtLeast(54.dp),
            start.width.toDp(), interval.width.toDp(), title.height.toDp(), start.height.toDp()
        )
    }
}

@Composable
internal fun TimelineColumn(
    day: JalaliDate, width: Dp, hour: Dp, weekly: Boolean, metrics: TimelineMetrics,
    now: Int?, blocks: List<Block>, selected: Slot?,
    pick: (Slot) -> Unit, create: (Int) -> Unit, open: (Reminder) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val px = with(LocalDensity.current) { hour.toPx() }
    val lead = if (weekly) 0.dp else metrics.gutter.coerceAtLeast(64.dp)
    val qualifier = if (weekly) day.dayOfWeekNameFa + "، " else ""
    Box(Modifier.width(width).height(hour * 24)) {
        Column {
            repeat(24) { h ->
                val time = clock(h * 60)
                Row(Modifier.fillMaxWidth().height(hour)
                    .background(if (now?.div(60) == h) colors.primaryContainer.copy(alpha = .32f) else colors.surface)
                    .clickable(onClickLabel = "انتخاب بازه") { pick(Slot(h * 60, h * 60 + 60)) }
                    .semantics { contentDescription = "${qualifier}انتخاب ساعت $time" }) {
                    if (!weekly) Text(time, Modifier.width(lead).padding(top = 8.dp, start = 6.dp),
                        style = MaterialTheme.typography.labelLarge)
                    Column(Modifier.weight(1f)) {
                        HorizontalDivider(color = colors.outlineVariant)
                        Spacer(Modifier.weight(1f))
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .4f))
                        Spacer(Modifier.weight(1f))
                    }
                    if (!weekly) IconButton(onClick = { create(h * 60) }) {
                        Icon(Icons.Default.Add, "افزودن رویداد ساعت $time")
                    }
                }
            }
        }
        val usable = (width - lead - if (weekly) 2.dp else 48.dp).coerceAtLeast(1.dp)
        // Draw the current-time marker below events so it cannot strike through their labels.
        if (now != null) HorizontalDivider(Modifier.offset(y = hour * (now / 60f)), thickness = 2.dp, color = colors.error)
        blocks.forEach { block ->
            val w = usable / block.lanes
            val top = hour * (block.time.start / 60f)
            val h = hour * ((block.time.end - block.time.start) / 60f)
            val event = block.event
            val start = clock(block.time.start)
            val interval = if (event.durationMinutes == 0) start else "$start تا ${clock(block.time.end)}"
            val hint = qualifier + event.title + "، " + interval
            Surface(
                modifier = Modifier.offset(lead + w * block.lane, top)
                    .size((w - 2.dp).coerceAtLeast(1.dp), h.coerceAtLeast(2.dp))
                    .semantics { contentDescription = hint },
                onClick = { open(event) }, shape = MaterialTheme.shapes.small,
                color = if (block.lane % 2 == 0) colors.secondaryContainer else colors.tertiaryContainer
            ) {
                val labelWidth = w - 10.dp
                EventLabel(event, if (labelWidth >= metrics.intervalWidth) interval else start,
                    labelWidth, h, weekly, metrics)
            }
        }
        if (selected != null) {
            var origin by remember { mutableStateOf(selected) }
            val latest by rememberUpdatedState(selected)
            val callback by rememberUpdatedState(pick)
            var distance by remember { mutableFloatStateOf(0f) }
            var edge by remember { mutableIntStateOf(0) }
            val top = hour * (selected.start / 60f)
            val h = hour * ((selected.end - selected.start) / 60f)
            Box(Modifier.offset(lead, top).size(usable, h)
                .background(colors.primary.copy(alpha = .86f), MaterialTheme.shapes.small)
                .border(2.dp, colors.primary, MaterialTheme.shapes.small)
                .semantics { contentDescription = "بازهٔ انتخابی" }
                .pointerInput(px) {
                    detectVerticalDragGestures(onDragStart = {
                        origin = latest
                        distance = 0f
                        edge = when {
                            it.y < size.height * .25f -> -1
                            it.y > size.height * .75f -> 1
                            else -> 0
                        }
                    }) { change, amount ->
                        change.consume()
                        distance += amount
                        callback(origin.drag(distance * 60 / px, edge))
                    }
                }) {
                HorizontalDivider(Modifier.align(Alignment.TopCenter).width(28.dp).padding(top = 4.dp), 2.dp, colors.onPrimary)
                if (h >= metrics.titleHeight + 12.dp) {
                    Text(clock(selected.start), Modifier.align(Alignment.Center), color = colors.onPrimary,
                        style = MaterialTheme.typography.labelLarge)
                }
                HorizontalDivider(Modifier.align(Alignment.BottomCenter).width(28.dp).padding(bottom = 4.dp), 2.dp, colors.onPrimary)
            }
        }
        VerticalDivider(Modifier.align(Alignment.CenterEnd), color = colors.outlineVariant)
    }
}

// Keep time geometry exact. A very short block still exposes its full accessible name and list entry.
@Composable
private fun EventLabel(
    event: Reminder, time: String, width: Dp, height: Dp, weekly: Boolean, metrics: TimelineMetrics
) {
    val type = MaterialTheme.typography
    if (height < metrics.detailHeight || width < metrics.startWidth) return
    if (height < metrics.titleHeight + 4.dp) {
        Text(event.title, Modifier.padding(horizontal = 4.dp), maxLines = 1,
            overflow = TextOverflow.Ellipsis, style = type.labelSmall)
        return
    }
    Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text(event.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = type.labelLarge)
        val room = height - metrics.titleHeight - 4.dp
        if (room >= metrics.detailHeight) {
            Text(time, style = type.labelSmall, maxLines = 1, softWrap = false)
        }
        if (room >= metrics.detailHeight * 2 && !weekly) {
            val details = listOfNotNull(event.location.takeIf { it.isNotBlank() },
                if (event.device != null) "تقویم گوشی" else if (!event.isEnabled) "بدون اعلان" else null)
            if (details.isNotEmpty()) Text(details.joinToString(" · "), maxLines = 1,
                overflow = TextOverflow.Ellipsis, style = type.labelSmall)
        }
    }
}
