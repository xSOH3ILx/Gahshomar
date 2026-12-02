package com.soh3il.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soh3il.core.designsystem.components.FarsiCard
import com.soh3il.core.designsystem.utils.PersianDigitVisualTransformation
import com.soh3il.core.designsystem.utils.toEnglishDigits
import com.soh3il.core.designsystem.utils.toIntStandardOrNull
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.designsystem.utils.toStandardDigits
import com.soh3il.core.jalali.DateConverter
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.CalendarTimeZone
import java.time.LocalDate

internal fun parseJalaliConversion(yearText: String, monthText: String, dayText: String): DateConverter.ConversionResult? {
    val year = yearText.toIntStandardOrNull() ?: return null
    val month = monthText.toIntStandardOrNull() ?: return null
    val day = dayText.toIntStandardOrNull() ?: return null
    if (year !in 1..9999 || month !in 1..12) return null
    val maxDay = JalaliDate.getDaysInMonth(year, month)
    if (day !in 1..maxDay) return null
    return runCatching { DateConverter.fromJalali(year, month, day) }.getOrNull()
}

internal fun parseGregorianConversion(yearText: String, monthText: String, dayText: String): DateConverter.ConversionResult? {
    val year = yearText.toIntStandardOrNull() ?: return null
    val month = monthText.toIntStandardOrNull() ?: return null
    val day = dayText.toIntStandardOrNull() ?: return null
    if (year !in 1..9999 || month !in 1..12) return null
    val maxDay = runCatching { java.time.YearMonth.of(year, month).lengthOfMonth() }.getOrNull() ?: return null
    if (day !in 1..maxDay) return null
    return runCatching { DateConverter.fromGregorian(year, month, day) }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateConverterDialog(
    onDismiss: () -> Unit
) {
    val todayJ = remember { JalaliDate.now() }
    val todayG = remember { LocalDate.now(CalendarTimeZone.current) }

    var mode by rememberSaveable { mutableIntStateOf(0) } // 0=From Jalali, 1=From Gregorian

    var jYear by rememberSaveable { mutableStateOf(todayJ.year.toString()) }
    var jMonth by rememberSaveable { mutableStateOf(todayJ.month.toString()) }
    var jDay by rememberSaveable { mutableStateOf(todayJ.day.toString()) }

    var gYear by rememberSaveable { mutableStateOf(todayG.year.toString()) }
    var gMonth by rememberSaveable { mutableStateOf(todayG.monthValue.toString()) }
    var gDay by rememberSaveable { mutableStateOf(todayG.dayOfMonth.toString()) }

    val conversionResult = remember(mode, jYear, jMonth, jDay, gYear, gMonth, gDay) {
        if (mode == 0) {
            parseJalaliConversion(jYear, jMonth, jDay)
        } else {
            parseGregorianConversion(gYear, gMonth, gDay)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن", fontWeight = FontWeight.Bold)
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    text = "مبدل پیشرفته تاریخ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Source Selector Segmented Row
                val modes = listOf("ورودی: خورشیدی", "ورودی: میلادی")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = mode == index,
                            onClick = { mode = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                            icon = {}
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (mode == index) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Input fields based on mode
                if (mode == 0) {
                    Text(
                        text = "تاریخ خورشیدی را وارد کنید:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = jDay,
                            onValueChange = { val s = it.toEnglishDigits(); if (s.length <= 2 && s.all { c -> c.isDigit() }) jDay = s },
                            label = { Text("روز") },
                            modifier = Modifier.weight(1f),
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = jMonth,
                            onValueChange = { val s = it.toEnglishDigits(); if (s.length <= 2 && s.all { c -> c.isDigit() }) jMonth = s },
                            label = { Text("ماه") },
                            modifier = Modifier.weight(1f),
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = jYear,
                            onValueChange = { val s = it.toEnglishDigits(); if (s.length <= 4 && s.all { c -> c.isDigit() }) jYear = s },
                            label = { Text("سال") },
                            modifier = Modifier.weight(1.5f),
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                } else {
                    Text(
                        text = "تاریخ میلادی را وارد کنید:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = gDay,
                            onValueChange = { val s = it.toEnglishDigits(); if (s.length <= 2 && s.all { c -> c.isDigit() }) gDay = s },
                            label = { Text("روز") },
                            modifier = Modifier.weight(1f),
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = gMonth,
                            onValueChange = { val s = it.toEnglishDigits(); if (s.length <= 2 && s.all { c -> c.isDigit() }) gMonth = s },
                            label = { Text("ماه") },
                            modifier = Modifier.weight(1f),
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = gYear,
                            onValueChange = { val s = it.toEnglishDigits(); if (s.length <= 4 && s.all { c -> c.isDigit() }) gYear = s },
                            label = { Text("سال") },
                            modifier = Modifier.weight(1.5f),
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Results Card
                if (conversionResult != null) {
                    FarsiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "نتایج معادل‌سازی",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            // 1. Jalali
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("خورشیدی:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${conversionResult.jalali.dayOfWeekNameFa}، ${conversionResult.jalali.day.toPersianDigits()} ${conversionResult.jalali.monthNameFa} ${conversionResult.jalali.year.toPersianDigits()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            // 2. Gregorian
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("میلادی:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val gregFaMonth = listOf(
                                    "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
                                    "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
                                ).getOrElse(conversionResult.gregorian.monthValue - 1) { "" }
                                val gregEnMonth = conversionResult.gregorian.month.name.lowercase().replaceFirstChar { it.uppercase() }
                                Text(
                                    "${conversionResult.gregorian.dayOfMonth.toPersianDigits()} $gregFaMonth (${conversionResult.gregorian.dayOfMonth.toPersianDigits()} $gregEnMonth ${conversionResult.gregorian.year.toPersianDigits()})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            // 3. Hijri
                            if (conversionResult.hijriYear > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("قمری محاسباتی:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "${conversionResult.hijriDay.toPersianDigits()} / ${conversionResult.hijriMonth.toPersianDigits()} / ${conversionResult.hijriYear.toPersianDigits()} هـ.ق",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            // Extra astronomical & cultural details
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("حیوان سال خورشیدی:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(conversionResult.yearAnimal, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("وضعیت سال خورشیدی:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (conversionResult.isJalaliLeap) "سال کبیسه" else "سال عادی", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("فاصله تا امروز:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(conversionResult.relativeDescriptionFa.toPersianDigits(), fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    )
}
