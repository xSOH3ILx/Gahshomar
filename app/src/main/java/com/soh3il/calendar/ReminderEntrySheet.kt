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
import com.soh3il.core.model.Reminder
import com.soh3il.feature.reminder.AddReminderSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReminderEntrySheet(
    selectedDate: JalaliDate,
    slotHour: Int?,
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
    } ?: selectedDate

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

    AddReminderSheet(
        initialDate = initialDate,
        initialHour = slotHour,
        existingReminder = existingReminder,
        onDismiss = onDismiss,
        onSaveReminder = { saveReminder(it) },
        isSaving = saving,
        onDeleteReminder = { deleteReminder(it) },
    )
}
