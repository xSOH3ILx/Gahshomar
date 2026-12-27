package com.soh3il.feature.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.utils.*
import com.soh3il.core.jalali.JalaliDate

internal fun birthDate(fields: List<String>, today: JalaliDate): JalaliDate? {
    val (y, m, d) = fields.map { it.toIntStandardOrNull() ?: return null }
    if (y !in 1..today.year || m !in 1..12 || d !in 1..JalaliDate.daysInMonth(y, m)) return null
    return JalaliDate(y, m, d).takeIf { it <= today }
}

@Composable
fun BirthDateDialog(initial: Long?, onDismiss: () -> Unit, save: (Long) -> Unit) {
    val current = initial?.let { JalaliDate.fromJdn(it) }
    var year by rememberSaveable { mutableStateOf(current?.year?.toString().orEmpty()) }
    var month by rememberSaveable { mutableStateOf(current?.month?.toString().orEmpty()) }
    var day by rememberSaveable { mutableStateOf(current?.day?.toString().orEmpty()) }
    val fields = listOf(year, month, day)
    val date = birthDate(fields, JalaliDate.now())
    val invalid = fields.none { it.isBlank() } && date == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تاریخ تولد خورشیدی") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("سال", "ماه", "روز").forEachIndexed { index, label ->
                        OutlinedTextField(
                            value = fields[index],
                            onValueChange = { input ->
                                if (input.length <= (if (index == 0) 4 else 2) && input.all { it.isDigit() }) {
                                    when (index) {
                                        0 -> year = input
                                        1 -> month = input
                                        else -> day = input
                                    }
                                }
                            },
                            label = { Text(label) },
                            singleLine = true,
                            isError = invalid,
                            visualTransformation = PersianDigitVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("birth-$index").weight(if (index == 0) 1.4f else 1f)
                        )
                    }
                }
                if (invalid) Text("تاریخ معتبر تا امروز را وارد کنید.", color = MaterialTheme.colorScheme.error)
                date?.let { Text("${it.day.toPersianDigits()} ${it.monthNameFa} ${it.year.toPersianDigits()}") }
            }
        },
        confirmButton = { TextButton(enabled = date != null, onClick = { date?.let { save(it.toJdn()) } }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
