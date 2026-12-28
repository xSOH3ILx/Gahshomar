package com.soh3il.feature.reminder

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.components.FarsiSwitchRow
import com.soh3il.core.designsystem.components.PersianDigitOutput
import com.soh3il.core.designsystem.utils.toIntStandardOrNull
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.feature.reminder.components.*

@Composable
internal fun EventFields(draft: ReminderDraftState, device: Boolean) = with(draft) {
    var picker by rememberSaveable { mutableStateOf("") }
    FarsiSwitchRow(title = "تمام‌روز", checked = allDay, onCheckedChange = {
        editingField = ""
        allDay = it
        if (!it && duration == 0) duration = 60
        chooseTime(selectedHour, selectedMinute)
    })
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    if (editingField.endsWith("Date")) {
        val start = editingField == "startDate"
        SolarInput(if (start) selectedDate else endDate, { editingField = "" }) {
            focus.clearFocus()
            if (start) {
                selectedDate = it
                chooseTime(selectedHour, selectedMinute)
            } else setEnd(it, endMinutes)
            editingField = ""
        }
    } else if (editingField.isEmpty()) {
        val start = "شروع  " + selectedDate.format().toPersianDigits()
        val end = "پایان  " + endDate.format().toPersianDigits()
        val labels = if (duration > 0 || allDay) listOf(start, end) else listOf(start)
        DateButtons(labels) { editingField = if (it == 0) "startDate" else "endDate" }
    }
    if (!allDay && !editingField.endsWith("Date")) {
        if (editingField.isNotEmpty()) {
            val start = editingField == "start"
            val minutes = if (start) startMinutes else endMinutes
            ReminderTimeEditor(if (start) "زمان شروع" else "زمان پایان", minutes / 60, minutes % 60,
                onDismiss = { editingField = "" }) { h, m ->
                focus.clearFocus()
                if (start) chooseTime(h, m) else setEnd(endDate, h * 60 + m)
                editingField = ""
            }
        } else {
            ReminderTimeCard(selectedHour, selectedMinute, { focus.clearFocus(); editingField = "start" })
            if (duration > 0) {
                val end = "%02d:%02d".format(java.util.Locale.ROOT, endMinutes / 60, endMinutes % 60).toPersianDigits()
                Row {
                    TextButton(onClick = { focus.clearFocus(); editingField = "end" }) { Text("تغییر پایان  $end") }
                    TextButton(onClick = { duration = 0; invalidEnd = false }) { Text("بدون پایان") }
                }
            } else TextButton(onClick = { duration = 60 }) { Text("افزودن زمان پایان") }
        }
    } else if (allDay) Text("تاریخ پایان هم جزو رویداد است. ساعت اعلان در صورت فعال بودن ۹ صبح است.")
    if (invalidEnd) Text("پایان باید بعد از شروع باشد. برای عبور از نیمه‌شب، تاریخ پایان را تغییر دهید.",
        color = MaterialTheme.colorScheme.error)
    when (picker) {
        "alert" -> CustomPreReminderDialog(initialPreReminder = null, onDismiss = { picker = "" }, onConfirm = {
            val offset = it.toMinutes().toInt()
            if (offset > 0) additional = (additional + offset).distinct()
            picker = ""
        })
    }
    TextButton(onClick = { details = !details }) { Text(if (details) "بستن جزئیات" else "جزئیات بیشتر") }
    if (details) {
        OutlinedTextField(location, { location = it }, Modifier.fillMaxWidth(), label = { Text("مکان") }, singleLine = true)
        ReminderDescription(description) { description = it }
        if (!device) additional.forEach { offset ->
            TextButton(onClick = { additional = additional - offset }) {
                Text("حذف هشدار  ${offset.toPersianDigits()} دقیقه قبل")
            }
        }
        if (!device) TextButton(onClick = { picker = "alert" }) { Text("افزودن هشدار دیگر") }
    }
}

@Composable
private fun DateButtons(labels: List<String>, onEdit: (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val widest = labels.maxOf { measurer.measure(it, style).size.width }
    val padding = 16.dp
    val minimum = with(LocalDensity.current) { widest.toDp() } + padding * 2
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            maxItemsInEachRow = if (maxWidth >= minimum * 2 + 8.dp) 2 else 1
        ) {
            labels.forEachIndexed { index, label ->
                OutlinedButton(
                    onClick = { onEdit(index) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = padding, vertical = 8.dp)
                ) { Text(label, style = style) }
            }
        }
    }
}

@Composable
private fun SolarInput(date: JalaliDate, close: () -> Unit, confirm: (JalaliDate) -> Unit) {
    val text = rememberTextFieldState(date.format())
    val parts = text.text.toString().split('/').map { it.toIntStandardOrNull() ?: 0 }
    val parsed = if (parts.size == 3 && parts[0] in 1..9999 && parts[1] in 1..12 &&
        parts[2] in 1..JalaliDate.daysInMonth(parts[0], parts[1])) JalaliDate(parts[0],parts[1],parts[2]) else null
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(state = text, label = { Text("سال/ماه/روز") }, lineLimits = TextFieldLineLimits.SingleLine,
            isError = parsed == null, supportingText = { Text(parsed?.dayOfWeekNameFa ?: "نمونه ۱۴۰۵/۰۱/۱۲") },
            outputTransformation = PersianDigitOutput,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
        Row {
            TextButton(enabled = (parsed ?: date) > JalaliDate(1, 1, 1),
                onClick = { text.setTextAndPlaceCursorAtEnd((parsed ?: date).plusDays(-1).format()) }) { Text("روز قبل") }
            TextButton(onClick = { text.setTextAndPlaceCursorAtEnd(JalaliDate.now().format()) }) { Text("امروز") }
            TextButton(enabled = (parsed ?: date).year < 9999,
                onClick = { text.setTextAndPlaceCursorAtEnd((parsed ?: date).plusDays(1).format()) }) { Text("روز بعد") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = close) { Text("انصراف") }
            TextButton(enabled = parsed != null, onClick = { parsed?.let(confirm) }) { Text("تأیید تاریخ") }
        }
    }
}
