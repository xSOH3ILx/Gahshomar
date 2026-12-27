package com.soh3il.feature.calendar.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    cellHeight: androidx.compose.ui.unit.Dp? = null,
    onClick: () -> Unit
) {
    val cellBackground = when {
        // Selected holidays stay red, never blue, per the product color contract.
        isSelected && isHoliday -> FarsiHolidayRed
        isSelected && isToday -> MaterialTheme.colorScheme.primary
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        isToday -> MaterialTheme.colorScheme.surfaceContainerHigh
        isHoliday -> MaterialTheme.colorScheme.errorContainer
        else -> Color.Transparent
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
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityDesc
                role = Role.Button
                selected = isSelected
            }
            .padding(3.dp)
            .clip(shape)
            .background(cellBackground)
            .border(
                width = if (isToday && !isSelected) 1.5.dp else 0.dp,
                color = if (isHoliday) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayNumber.toPersianDigits(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    // [LOCKED RULE] Selected holidays keep the red fill with white text.
                    isSelected && isHoliday -> Color.White
                    isSelected && isToday -> MaterialTheme.colorScheme.onPrimary
                    isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                    isToday && !isHoliday -> MaterialTheme.colorScheme.primary
                    isHoliday -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onBackground
                }
            )
            if (hasReminder) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected && isHoliday) Color.White
                            else if (isSelected && isToday) MaterialTheme.colorScheme.onPrimary
                            else if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                            else if (isHoliday) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                )
            }
        }
    }
}
