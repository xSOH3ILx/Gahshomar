package com.soh3il.feature.calendar

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soh3il.core.model.CalendarMode

private val CalendarMode.label: String
    get() = when (this) {
        CalendarMode.MONTH -> "ماهانه"
        CalendarMode.DAY -> "روزانه"
        CalendarMode.WEEK -> "هفتگی"
        CalendarMode.AGENDA -> "رویدادها"
    }

@Composable
internal fun CalendarModeSelector(selected: CalendarMode, select: (CalendarMode) -> Unit) {
    val modes = CalendarMode.entries
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val type = MaterialTheme.typography
    val padding = 3.dp
    // Size all four labels together. Reserve the bold width before a tab becomes selected.
    fun minimumWidth(style: TextStyle) = with(density) {
        val bold = style.copy(fontWeight = FontWeight.Bold)
        val label = modes.maxOf { measurer.measure(it.label, bold).size.width }.toDp()
        (label + padding * 2 + 2.dp).coerceAtLeast(48.dp) * modes.size
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        val style = if (maxWidth >= minimumWidth(type.labelLarge)) type.labelLarge else type.labelMedium
        val width = maxOf(maxWidth, minimumWidth(style))
        val scroll = if (width > maxWidth) Modifier.horizontalScroll(rememberScrollState()) else Modifier
        SingleChoiceSegmentedButtonRow(scroll.width(width).height(IntrinsicSize.Max)) {
            modes.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = mode == selected,
                    onClick = { select(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                    icon = {},
                    contentPadding = PaddingValues(horizontal = padding, vertical = 8.dp),
                    modifier = Modifier.fillMaxHeight().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = mode.label,
                        style = style,
                        maxLines = 1,
                        fontWeight = if (selected == mode) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
