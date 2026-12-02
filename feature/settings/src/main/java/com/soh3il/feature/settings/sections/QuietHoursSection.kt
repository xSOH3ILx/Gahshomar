package com.soh3il.feature.settings.sections

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.designsystem.components.FarsiSwitchRow
import com.soh3il.core.designsystem.utils.toPersianDigits

@Composable
fun QuietHoursSection(context: Context) {
// Quiet hours
var quietEnabled by remember { mutableStateOf(UserPreferences.isQuietHoursEnabled(context)) }
var quietStart by remember { mutableStateOf(UserPreferences.getQuietStartMinute(context)) }
var quietEnd by remember { mutableStateOf(UserPreferences.getQuietEndMinute(context)) }
Column(
    modifier = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .padding(bottom = if (quietEnabled) 10.dp else 0.dp)
) {
    FarsiSwitchRow(
        title = "ساعات سکوت",
        subtitle = "در این بازه صدای هشدار یادآورها پخش نمی‌شود و اعلان بی‌صدا می‌آید.",
        checked = quietEnabled,
        onCheckedChange = { enabled ->
            quietEnabled = enabled
            UserPreferences.setQuietHoursEnabled(context, enabled)
        }
    )

    if (quietEnabled) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuietTimeRow(
                label = "شروع سکوت",
                minuteOfDay = quietStart,
                onSelected = { quietStart = it; UserPreferences.setQuietStartMinute(context, it) }
            )
            QuietTimeRow(
                label = "پایان سکوت",
                minuteOfDay = quietEnd,
                onSelected = { quietEnd = it; UserPreferences.setQuietEndMinute(context, it) }
            )
        }
    }
}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietTimeRow(
    label: String,
    minuteOfDay: Int,
    onSelected: (Int) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button) { showPicker = true }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = String.format(java.util.Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60).toPersianDigits(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
    if (showPicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = minuteOfDay / 60,
            initialMinute = minuteOfDay % 60,
            is24Hour = true
        )
        var useKeyboardInput by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onSelected(timePickerState.hour * 60 + timePickerState.minute)
                    showPicker = false
                }) { Text("تأیید") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("انصراف") }
            },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                        Icon(
                            imageVector = if (useKeyboardInput) Icons.Default.AccessTime else Icons.Default.Keyboard,
                            contentDescription = if (useKeyboardInput) "نمایش ساعت" else "ورود عددی"
                        )
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    if (useKeyboardInput) {
                        TimeInput(state = timePickerState)
                    } else {
                        TimePicker(state = timePickerState)
                    }
                }
            }
        )
    }
}
