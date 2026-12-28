package com.soh3il.feature.reminder.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.components.FarsiNumberField
import com.soh3il.core.designsystem.utils.toIntStandardOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderTimeEditor(
    label: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val clock = rememberTimePickerState(initialHour, initialMinute, is24Hour = true)
    var numeric by rememberSaveable { mutableStateOf(true) }
    val hour = rememberTextFieldState(initialHour.toString().padStart(2, '0'))
    val minute = rememberTextFieldState(initialMinute.toString().padStart(2, '0'))
    val hourNumber = hour.text.toString().toIntStandardOrNull()
    val minuteNumber = minute.text.toString().toIntStandardOrNull()
    val valid = hourNumber in 0..23 && minuteNumber in 0..59
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = {
                if (numeric && valid) {
                    clock.hour = requireNotNull(hourNumber)
                    clock.minute = requireNotNull(minuteNumber)
                } else if (!numeric) {
                    hour.setTextAndPlaceCursorAtEnd(clock.hour.toString().padStart(2, '0'))
                    minute.setTextAndPlaceCursorAtEnd(clock.minute.toString().padStart(2, '0'))
                }
                numeric = !numeric
            }) {
                if (numeric) Icon(Icons.Default.AccessTime, "نمایش ساعت")
                else Icon(Icons.Default.Keyboard, "ورود عددی")
            }
        }
        if (numeric) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FarsiNumberField(hour, "ساعت", 2, Modifier.weight(1f), hourNumber !in 0..23, "۰ تا ۲۳")
                FarsiNumberField(minute, "دقیقه", 2, Modifier.weight(1f), minuteNumber !in 0..59, "۰ تا ۵۹")
            }
        } else TimePicker(state = clock)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("انصراف") }
            TextButton(enabled = !numeric || valid, onClick = {
                if (numeric) onConfirm(requireNotNull(hourNumber), requireNotNull(minuteNumber))
                else onConfirm(clock.hour, clock.minute)
            }) { Text("تایید زمان") }
        }
    }
}
