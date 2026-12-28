package com.soh3il.feature.reminder

import android.widget.Toast
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soh3il.core.designsystem.components.FarsiCard
import com.soh3il.core.designsystem.components.FarsiSwitchRow
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder
import com.soh3il.core.model.ReminderCategory
import com.soh3il.feature.reminder.components.CustomPreReminderDialog
import com.soh3il.feature.reminder.components.CustomRecurrenceDialog
import com.soh3il.feature.reminder.components.DeleteReminderDialog
import com.soh3il.feature.reminder.components.ReminderCategorySection
import com.soh3il.feature.reminder.components.ReminderFormFields
import com.soh3il.feature.reminder.components.ReminderPreNotificationSection
import com.soh3il.feature.reminder.components.ReminderRecurrenceSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReminderSheet(
    initialDate: JalaliDate = JalaliDate.now(),
    existingReminder: Reminder? = null,
    onDismiss: () -> Unit,
    onSaveReminder: (Reminder) -> Unit,
    onDeleteReminder: ((Reminder) -> Unit)? = null,
    initialHour: Int? = null,
    initialMinute: Int = 0,
    initialDuration: Int = 60,
    initialAllDay: Boolean = false,
    occurrence: JalaliDate? = null,
    defaultDevice: Boolean = false,
    onDevice: ((Reminder) -> Boolean)? = null,
    isSaving: Boolean = false
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val context = LocalContext.current
    var showTitleError by rememberSaveable { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val titleBounds = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    var device by rememberSaveable { mutableStateOf(defaultDevice && onDevice != null && existingReminder == null) }
    var handedOff by rememberSaveable { mutableStateOf(false) }
    val draft = rememberSaveable(existingReminder?.id, initialDate, initialHour, saver = ReminderDraftState.Saver) {
        ReminderDraftState(
            initialDate,
            existingReminder,
            initialHour = initialHour, initialMinute = initialMinute,
            initialDuration = initialDuration, initialAllDay = initialAllDay,
            defaultPreReminderMinutes = if (existingReminder == null) {
                com.soh3il.core.database.preferences.UserPreferences.getDefaultReminderMinutes(context)
            } else null
        )
    }
    if (handedOff) androidx.compose.material3.AlertDialog(
        onDismissRequest = { handedOff = false },
        title = { Text("بازگشت از تقویم گوشی") },
        text = { Text("اگر در تقویم گوشی ذخیره کردید، فرم را ببندید. در گاه‌شمار کپی دیگری ساخته نشد.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("بستن فرم") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { handedOff = false }) { Text("ادامهٔ ویرایش") } }
    )
    with(draft) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            ReminderSheetLayout(saveAction = {
                ReminderSaveButton(
                    device = device,
                    isEditing = existingReminder != null,
                    eventOnly = !reminderEnabled,
                    enabled = !isSaving && !invalidEnd && editingField.isEmpty(),
                    onClick = {
                        if (title.isBlank()) {
                            showTitleError = true
                            titleFocus.requestFocus()
                            scope.launch {
                                // Wait for the supporting text to be measured with the input.
                                withFrameNanos { }
                                titleBounds.bringIntoView()
                            }
                            return@ReminderSaveButton
                        }
                        if (device && onDevice != null) {
                            handedOff = onDevice(buildEvent(null))
                            return@ReminderSaveButton
                        }
                        if (reminderEnabled && recurrenceType == RecurrenceType.NONE &&
                            selectedDate.toEpochMillis(if (allDay) 9 else selectedHour, if (allDay) 0 else selectedMinute) <= System.currentTimeMillis()) {
                            Toast.makeText(context, "زمان یادآور گذشته است؛ زمان آینده انتخاب کنید یا یادآور را غیرفعال کنید.", Toast.LENGTH_LONG).show()
                            return@ReminderSaveButton
                        }
                        onSaveReminder(buildEvent(existingReminder))
                    }
                )
            }) {
                // 1. Header with Close Button and Jalali Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (existingReminder != null) "ویرایش یادآور" else if (initialHour != null) "ثبت رویداد" else "افزودن یادآور جدید",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${selectedDate.dayOfWeekNameFa}، ${selectedDate.day.toPersianDigits()} ${selectedDate.monthNameFa} ${selectedDate.year.toPersianDigits()}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "بستن",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                occurrence?.let {
                    Text("نوبت ${it.format().toPersianDigits()}، تغییرات روی کل مجموعه اعمال می‌شود.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(16.dp))

                // 2. Title & Description Input Fields
                ReminderFormFields(
                    modifier = Modifier.focusRequester(titleFocus).bringIntoViewRequester(titleBounds),
                    title = title,
                    onTitleChange = {
                        title = it
                        if (it.isNotBlank()) showTitleError = false
                    },
                    titleError = showTitleError && title.isBlank()
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (existingReminder == null && onDevice != null) FarsiSwitchRow(
                    title = if (device) "مقصد ثبت، تقویم گوشی" else "مقصد ثبت، گاه‌شمار",
                    subtitle = if (device) "حساب، رنگ، تکرار و هشدار را در برنامهٔ مقصد بررسی کنید. مدت بدون پایان یک ساعت در نظر گرفته می‌شود." else "برای ثبت در تقویم گوشی کلید را روشن کنید.",
                    checked = device, onCheckedChange = { device = it; handedOff = false }
                )
                EventFields(draft, device)
                if (details) {
                    // 4. Solar Recurrence Section
                    ReminderRecurrenceSection(
                        recurrenceType = recurrenceType,
                        recurrenceInterval = recurrenceInterval,
                        onRecurrenceTypeChange = { type ->
                            recurrenceType = type
                            recurrenceExpanded = true
                            if (type == RecurrenceType.NONE) recurrenceInterval = 1
                        },
                        onCustomizeIntervalClick = {
                            if (recurrenceType == RecurrenceType.NONE) {
                                recurrenceType = RecurrenceType.DAILY
                            }
                            showCustomRecurrenceDialog = true
                        },
                        expanded = recurrenceExpanded,
                        onExpandedChange = { recurrenceExpanded = !recurrenceExpanded }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!device) {
                        // 5. Pre-Reminder Section
                        ReminderPreNotificationSection(
                            selectedPreReminderMinutes = selectedPreReminderMinutes,
                            customPreReminder = customPreReminder,
                            isCustomPreReminderSelected = isCustomPreReminderSelected,
                            onPresetSelected = { mins ->
                                isCustomPreReminderSelected = false
                                selectedPreReminderMinutes = mins
                            },
                            onCustomChipSelected = {
                                isCustomPreReminderSelected = true
                                selectedPreReminderMinutes = null
                            },
                            onCustomizeClick = { showCustomPreReminderDialog = true },
                            expanded = preReminderExpanded,
                            onExpandedChange = { preReminderExpanded = !preReminderExpanded }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // 6. Category & Color Section
                        ReminderCategorySection(
                            selectedColorHex = selectedColorHex,
                            onCategorySelected = { cat ->
                                selectedColorHex = cat.colorHex
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                    }
                }
                if (!device) FarsiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FarsiSwitchRow(
                            title = "یادآور فعال باشد",
                            subtitle = if (!reminderEnabled && duration == 0 && !allDay && recurrenceType != RecurrenceType.NONE)
                                "تا فعال شدن یادآور، تکرارها در تقویم نمایش داده نمی‌شوند." else null,
                            checked = reminderEnabled,
                            onCheckedChange = { chooseNotification(it) },
                            enabled = !isSaving
                        )
                        if (details) FarsiSwitchRow(
                            title = "شمارش معکوس تا رویداد",
                            subtitle = "نمایش روزشمار این رویداد در تب رویدادها",
                            checked = showCountdown,
                            onCheckedChange = { showCountdown = it },
                            enabled = !isSaving
                        )
                    }
                }
                if (existingReminder != null && onDeleteReminder != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ReminderDeleteButton(
                        enabled = !isSaving,
                        onClick = { showDeleteConfirmDialog = true }
                    )
                }
            }
        }

        // Custom Pre-Reminder Dialog
        if (showCustomPreReminderDialog) {
            CustomPreReminderDialog(
                initialPreReminder = customPreReminder,
                onDismiss = { showCustomPreReminderDialog = false },
                onConfirm = { pre ->
                    customPreReminder = pre
                    isCustomPreReminderSelected = true
                    selectedPreReminderMinutes = null
                    showCustomPreReminderDialog = false
                }
            )
        }

        // Custom Recurrence Interval Dialog
        if (showCustomRecurrenceDialog) {
            CustomRecurrenceDialog(
                recurrenceType = recurrenceType,
                initialInterval = recurrenceInterval,
                initialDate = selectedDate,
                onDismiss = { showCustomRecurrenceDialog = false },
                onConfirm = { interval ->
                    recurrenceInterval = interval
                    showCustomRecurrenceDialog = false
                }
            )
        }

        // Delete Confirmation Dialog
        if (showDeleteConfirmDialog && existingReminder != null && onDeleteReminder != null) {
            DeleteReminderDialog(
                reminder = existingReminder,
                onDismiss = { showDeleteConfirmDialog = false },
                onConfirmDelete = {
                    showDeleteConfirmDialog = false
                    onDeleteReminder(existingReminder)
                }
            )
        }
    }
}
