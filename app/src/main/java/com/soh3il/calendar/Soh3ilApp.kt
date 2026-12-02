package com.soh3il.calendar

import android.app.Application
import android.content.ComponentCallbacks
import android.content.res.Configuration
import com.soh3il.calendar.widget.CalendarAppWidgetProvider
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.jalali.CalendarTimeZone
import com.soh3il.core.scheduler.AlarmMigration
import com.soh3il.core.scheduler.IcsHelper
import com.soh3il.core.scheduler.LiveIconHelper
import com.soh3il.core.scheduler.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class Soh3ilApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CalendarTimeZone.current = CalendarTimeZone.resolvePreference(UserPreferences.getCalendarZone(this))
        LocalCrashReporter.install(this)
        com.soh3il.core.scheduler.DateStatusRecovery.install(this)
        com.soh3il.core.scheduler.PersistentNotificationHelper.updateNotification(this)
        com.soh3il.core.scheduler.CalendarKeepAliveService.start(this)
        NotificationHelper.createNotificationChannel(this)
        LiveIconHelper.validateAndHealLauncherAliases(this)
        registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                CalendarAppWidgetProvider.requestUpdate(this@Soh3ilApp)
            }

            override fun onLowMemory() = Unit
        })
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val migrated = withTimeoutOrNull(8_500L) { AlarmMigration.migrate(this@Soh3ilApp) }
                if (migrated == null) {
                    android.util.Log.w("AlarmMigration", "Alarm migration timed out")
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.e("AlarmMigration", "Alarm migration failed: ${error.javaClass.simpleName}")
            }
            try {
                if (UserPreferences.isAutoBackupEnabled(this@Soh3ilApp)) {
                    val db = Soh3ilDatabase.getInstance(this@Soh3ilApp)
                    val active = db.reminderDao().getAllActiveRemindersSync().map { it.toDomain() }
                    IcsHelper.runAutoBackupIfNeeded(this@Soh3ilApp, active)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.w("AutoBackup", "Daily backup failed: ${error.javaClass.simpleName}")
            }
        }
    }
}
