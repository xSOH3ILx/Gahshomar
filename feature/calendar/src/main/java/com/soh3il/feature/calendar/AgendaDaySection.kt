package com.soh3il.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.soh3il.core.designsystem.components.FarsiBadge
import com.soh3il.core.designsystem.components.FarsiCard
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.intervalOn
import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder

@Composable
internal fun AgendaDayHeader(
    item: AgendaDayItem,
    onOpenDate: (JalaliDate) -> Unit,
    onAdd: (JalaliDate) -> Unit
) {
    val date = item.date
    val isDayOff = date.dayOfWeek == 7 || item.occasions.any { it.isHoliday }
    val colors = MaterialTheme.colorScheme
    val largeText = LocalDensity.current.fontScale > 1.2f
    Row(
        Modifier.fillMaxWidth().background(colors.surface).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(onClickLabel = "نمای روزانه") { onOpenDate(date) }
                .semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.isToday || item.isTomorrow) {
                Text(
                    text = if (item.isToday) "امروز" else "فردا",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isToday) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier.background(
                        if (item.isToday) colors.primary else colors.surfaceContainerHigh,
                        MaterialTheme.shapes.extraSmall
                    ).padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Spacer(Modifier.size(8.dp))
            }
            Text(
                text = "${date.dayOfWeekNameFa}، ${date.day.toPersianDigits()} ${date.monthNameFa}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDayOff) colors.error else colors.onSurface
            )
        }
        if (largeText) {
            IconButton(onClick = { onAdd(date) }) {
                Icon(Icons.Default.Add, "افزودن رویداد", tint = colors.primary)
            }
        } else {
            TextButton(onClick = { onAdd(date) }) { Text("افزودن رویداد") }
        }
    }
}

@Composable
internal fun AgendaDaySection(
    item: AgendaDayItem,
    onReminderClick: (Reminder) -> Unit,
    onToggleReminderCountdown: ((Reminder) -> Unit)? = null
) {
    val date = item.date
    Column(modifier = Modifier.fillMaxWidth()) {
        // Occasions under date
        item.occasions.forEach { occ ->
            FarsiBadge(
                text = occ.titleFa,
                isHoliday = occ.isHoliday,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        // Reminders under date
        if (item.reminders.isEmpty()) {
            Text(
                text = "بدون یادآور",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        } else {
            item.reminders.forEach { rem ->
                FarsiCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    onClick = { onReminderClick(rem) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val reminderColor = try {
                            Color(rem.colorHex.toColorInt())
                        } catch (_: Exception) {
                            MaterialTheme.colorScheme.primary
                        }

                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(reminderColor)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = rem.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (rem.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = if (rem.isEnabled || rem.durationMinutes > 0) null else TextDecoration.LineThrough
                            )
                            val timeStr = rem.intervalOn(date, includeHour = true).toPersianDigits()
                            val recurrenceDetail = when (rem.recurrence.type) {
                                RecurrenceType.NONE -> null
                                RecurrenceType.DAILY -> if (rem.recurrence.interval <= 1) "روزانه" else "هر ${rem.recurrence.interval.toPersianDigits()} روز یکبار"
                                RecurrenceType.WEEKLY -> if (rem.recurrence.interval <= 1) "هفتگی" else "هر ${rem.recurrence.interval.toPersianDigits()} هفته یکبار"
                                RecurrenceType.MONTHLY_JALALI -> if (rem.recurrence.interval <= 1) "ماهانه" else "هر ${rem.recurrence.interval.toPersianDigits()} ماه یکبار"
                                RecurrenceType.YEARLY_JALALI -> if (rem.recurrence.interval <= 1) "سالانه" else "هر ${rem.recurrence.interval.toPersianDigits()} سال یکبار"
                                RecurrenceType.MONTHLY_GREGORIAN -> "هر ${rem.recurrence.interval.toPersianDigits()} ماه میلادی"
                                RecurrenceType.YEARLY_GREGORIAN -> "هر ${rem.recurrence.interval.toPersianDigits()} سال میلادی"
                            }
                            val subtitle = listOfNotNull(
                                timeStr,
                                if (rem.device != null) "تقویم گوشی" else null,
                                recurrenceDetail,
                                if (rem.isEnabled) null else if (rem.durationMinutes > 0) "بدون اعلان" else "انجام‌شده"
                            ).joinToString(" • ")
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (rem.device == null && rem.isEnabled && onToggleReminderCountdown != null) {
                            IconButton(
                                onClick = { onToggleReminderCountdown(rem) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = if (rem.showCountdown) "حذف از شمارش معکوس" else "افزودن به شمارش معکوس",
                                    tint = if (rem.showCountdown) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش یادآور",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
