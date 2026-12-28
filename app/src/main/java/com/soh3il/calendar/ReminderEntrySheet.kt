package com.soh3il.calendar

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.visibleOn
import com.soh3il.core.model.Reminder
import com.soh3il.feature.reminder.AddReminderSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReminderEntrySheet(
    target: EditorTarget,
    existingReminder: Reminder?,
    context: Context,
    db: Soh3ilDatabase,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
) {
    var saving by remember { mutableStateOf(false) }
    val initialDate = existingReminder?.let {
        JalaliDate(it.jalaliYear, it.jalaliMonth, it.jalaliDay)
    } ?: JalaliDate.fromJdn(target.date)

    fun showRetry(message: String, retry: () -> Unit) {
        coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "$message؛ دوباره تلاش کنید.",
                actionLabel = "تلاش دوباره",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) retry()
        }
    }

    fun saveReminder(reminder: Reminder) {
        if (saving) return
        saving = true
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) { ReminderMutations.save(context, db, reminder) }
                onDismiss()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                showRetry("ذخیره یا زمان‌بندی انجام نشد") { saveReminder(reminder) }
            } finally {
                saving = false
            }
        }
    }

    fun deleteReminder(reminder: Reminder) {
        if (saving) return
        saving = true
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) { ReminderMutations.delete(context, db, reminder) }
                onDismiss()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                showRetry("حذف کامل نشد") { deleteReminder(reminder) }
            } finally {
                saving = false
            }
        }
    }

    val devices = com.soh3il.calendar.integrations.DeviceEvents
    AddReminderSheet(
        initialDate = initialDate,
        occurrence = JalaliDate.fromJdn(target.date).takeIf {
            existingReminder != null && existingReminder.recurrence.type != com.soh3il.core.model.RecurrenceType.NONE &&
                existingReminder.visibleOn(it)
        },
        initialHour = target.start?.div(60), initialMinute = target.start?.rem(60) ?: 0,
        initialDuration = target.duration, initialAllDay = target.allDay,
        existingReminder = existingReminder,
        onDismiss = onDismiss,
        onSaveReminder = { saveReminder(it) },
        defaultDevice = devices.prefs(context).getBoolean("defaultDevice", false),
        onDevice = { event ->
            try {
                context.startActivity(devices.insert(event))
                true
            } catch (e: IllegalArgumentException) {
                android.widget.Toast.makeText(context, e.message ?: "قاعده پشتیبانی نمی‌شود", android.widget.Toast.LENGTH_LONG).show()
                false
            } catch (_: RuntimeException) {
                android.widget.Toast.makeText(context, "تقویم گوشی باز نشد. پیش‌نویس برای ثبت محلی حفظ شد.",
                    android.widget.Toast.LENGTH_LONG).show()
                false
            }
        },
        isSaving = saving,
        onDeleteReminder = { deleteReminder(it) },
    )
}
