package com.soh3il.feature.calendar.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.theme.FarsiHolidayRed
import com.soh3il.core.designsystem.utils.toPersianDigits

@Composable
fun DayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    isHoliday: Boolean,
    isFriday: Boolean = false,
    isOfficialHoliday: Boolean = isHoliday,
    hasReminder: Boolean,
    monthName: String = "",
    eventsCount: Int = 0,
    cellHeight: Dp? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val cellBackground = when {
        // Selected holidays stay red, never blue, per the product color contract.
        isSelected && isHoliday -> FarsiHolidayRed
        isSelected && isToday -> colors.primary
        isSelected -> colors.secondaryContainer
        isHoliday -> colors.errorContainer
        isToday -> colors.surfaceContainerHigh
        else -> Color.Transparent
    }

    val dayColor = when {
        isSelected && isHoliday -> Color.White
        isSelected && isToday -> colors.onPrimary
        isSelected -> colors.onSecondaryContainer
        isHoliday -> colors.onErrorContainer
        isToday -> colors.primary
        else -> colors.onSurface
    }

    val accessibilityDesc = buildString {
        append(dayNumber.toPersianDigits())
        if (monthName.isNotBlank()) append(" $monthName")
        if (isToday) append("، امروز")
        if (isFriday) append("، جمعه")
        if (isOfficialHoliday) append("، تعطیل رسمی")
        if (eventsCount > 0) {
            append("، دارای ${eventsCount.toPersianDigits()} یادآور")
        } else if (hasReminder) {
            append("، دارای یادآور")
        }
    }

    val shape = MaterialTheme.shapes.medium
    // A zero-width Compose border still draws a hairline. Only today needs an outline.
    val outline = if (isToday && !isSelected) {
        Modifier.border(1.5.dp, colors.primary, shape)
    } else Modifier
    val cellSizeModifier = if (cellHeight != null) {
        Modifier
            .fillMaxWidth()
            .height(cellHeight)
    } else {
        Modifier
            .aspectRatio(1f)
            .heightIn(min = 48.dp)
    }
    Box(
        modifier = cellSizeModifier
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "ثبت رویداد تمام‌روز")
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityDesc
                role = Role.Button
                selected = isSelected
            }
            .padding(3.dp)
            .clip(shape)
            .background(cellBackground)
            .then(outline),
        contentAlignment = Alignment.Center
    ) {
        // Keep every date on the same baseline, including days with an event dot.
        Text(
            text = dayNumber.toPersianDigits(),
            modifier = Modifier.padding(bottom = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
            color = dayColor
        )
        if (hasReminder) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).size(6.dp)
                    .background(if (isSelected || isHoliday) dayColor else colors.primary, CircleShape)
            )
        }
    }
}
