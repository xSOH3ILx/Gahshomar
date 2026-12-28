package com.soh3il.calendar

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import com.soh3il.calendar.widget.CalendarAppWidgetProvider
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.model.AppTheme
import com.soh3il.core.model.Reminder
import com.soh3il.core.scheduler.IcsHelper
import com.soh3il.core.scheduler.MidnightReceiver
import com.soh3il.core.scheduler.PersistentNotificationHelper
import com.soh3il.feature.settings.SettingsScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsTab(
    context: Context,
    coroutineScope: CoroutineScope,
    db: Soh3ilDatabase,
    reminders: List<Reminder>,
    openConverterTrigger: Boolean,
    onConverterHandled: () -> Unit,
    integrationRefreshVersion: Int,
    onRefresh: () -> Unit,
    onShowWidgetPicker: () -> Unit,
    currentTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    isAmoled: Boolean,
    onAmoledToggled: (Boolean) -> Unit,
    currentVersion: String,
    syncCalendar: () -> Unit,
    contactsPermissionGranted: Boolean,
    onRequestContactsPermission: () -> Unit,
) {
    SettingsScreen(
        openDateConverterRequested = openConverterTrigger,
        onDateConverterRequestHandled = onConverterHandled,
        refreshVersion = integrationRefreshVersion,
        onWidgetsClick = onShowWidgetPicker,
        currentTheme = currentTheme,
        onThemeSelected = onThemeSelected,
        isAmoled = isAmoled,
        onAmoledToggled = onAmoledToggled,
        currentVersionName = currentVersion,
        onPersistentNotificationToggled = { enabled ->
            if (enabled) {
                PersistentNotificationHelper.updateNotification(context, reminders)
            } else {
                PersistentNotificationHelper.cancelNotification(context)
            }
            CalendarAppWidgetProvider.requestUpdate(context)
        },
        onExportIcsClick = {
            coroutineScope.launch {
                try {
                    IcsHelper.shareIcsFile(context, reminders)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    Toast.makeText(context, "فایل خروجی ساخته نشد؛ اطلاعات یادآورها را بررسی کنید.", Toast.LENGTH_LONG).show()
                }
            }
        },
        backupControls = {
            com.soh3il.calendar.integrations.DeviceCalendarSettings(context)
            BackupControls(context, db)
        },
        onAutoBackupToggled = { enabled ->
            UserPreferences.setAutoBackupEnabled(context, enabled)
            BackupJob.reconcile(context)
            if (enabled) {
                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        BackupJob.backup(context)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        withContext(Dispatchers.Main) { Toast.makeText(context, "پشتیبان‌گیری انجام نشد", Toast.LENGTH_LONG).show() }
                    }
                }
            }
        },
        onCalendarZoneChanged = {
            onRefresh()
            coroutineScope.launch(Dispatchers.IO) {
                MidnightReceiver.refreshNow(context, Intent.ACTION_TIMEZONE_CHANGED)
            }
        },
        onImportIcsUri = { uri ->
            coroutineScope.launch(Dispatchers.IO) {
                val result = try {
                    ReminderMutations.importIcs(context, db, uri)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Result.failure(error)
                }
                withContext(Dispatchers.Main) {
                    val message = result.fold(
                        onSuccess = { (total, added) ->
                            if (total > added) {
                                "${added.toPersianDigits()} یادآور جدید وارد شد (${(total - added).toPersianDigits()} مورد تکراری نادیده گرفته شد)"
                            } else {
                                "${added.toPersianDigits()} یادآور وارد شد"
                            }
                        },
                        onFailure = { error ->
                            if (error is IllegalArgumentException) error.message ?: "فایل تقویم معتبر نیست"
                            else "ورود کامل نشد؛ ممکن است بعضی موارد قبلاً ثبت شده باشند. فایل و یادآورها را بررسی کنید."
                        }
                    )
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
        },
        onSyncCalendarClick = syncCalendar,
        contactBirthdaysEnabled = UserPreferences.isContactBirthdaysEnabled(context),
        contactsPermissionGranted = contactsPermissionGranted,
        onContactBirthdaysToggled = { enabled ->
            if (enabled && !contactsPermissionGranted) {
                onRequestContactsPermission()
            } else {
                UserPreferences.setContactBirthdaysEnabled(context, enabled)
                onRefresh()
            }
        },
    )
}
