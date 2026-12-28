package com.soh3il.calendar.rollover

import android.app.AlarmManager
import com.soh3il.calendar.alarms.broadcastIntent
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.SystemClock
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.scheduler.MidnightScheduler
import com.soh3il.core.scheduler.PersistentNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.TimeZone
import android.app.Notification
import android.app.NotificationChannel
import android.content.Intent
import android.os.PowerManager
import com.soh3il.core.jalali.CalendarTimeZone
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.scheduler.MidnightReceiver
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"])
class DateRolloverTest {
    private fun registeredReceivers(app: Application, signal: Intent) =
        shadowOf(app).registeredReceivers.filter { it.intentFilter.matchAction(signal.action) }
            .map { it.broadcastReceiver }


    @Test fun midnightAlarmUsesTheSameTehranDayAsTheDisplayedDate() {
        val previous = TimeZone.getDefault()
        val previousZone = CalendarTimeZone.current
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            CalendarTimeZone.current = CalendarTimeZone.TEHRAN
            SystemClock.setCurrentTimeMillis(Instant.parse("2026-11-15T19:00:00Z").toEpochMilli())
            val context = RuntimeEnvironment.getApplication()
            MidnightScheduler.scheduleMidnightAlarm(context)
            val alarm = requireNotNull(shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm())
            assertEquals(Instant.parse("2026-11-15T20:30:05Z").toEpochMilli(), alarm.triggerAtMs)
        } finally {
            CalendarTimeZone.current = previousZone
            TimeZone.setDefault(previous)
        }
    }

    @Test fun enablingDateAtProcessStartupDoesNotRequireOpeningTheActivity() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        // Application startup is the real boundary reached when an alarm starts a dead process.
        com.soh3il.calendar.Soh3ilApp().also { app ->
            org.robolectric.util.ReflectionHelpers.callInstanceMethod<Void>(
                Application::class.java, app, "attach",
                org.robolectric.util.ReflectionHelpers.ClassParameter.from(Context::class.java, context)
            )
            app.onCreate()
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(manager.activeNotifications.firstOrNull { it.id == 2001 })
    }

    @Test fun dateAndAlarmSurviveDatabaseFailureOnTheNewSolarMonth() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        SystemClock.setCurrentTimeMillis(JalaliDate(1405, 12, 29).toEpochMillis(23, 59))
        PersistentNotificationHelper.updateNotification(context, emptyList())
        SystemClock.setCurrentTimeMillis(JalaliDate(1406, 1, 1).toEpochMillis(0, 0, 6))
        try {
            MidnightReceiver.refreshNow(context, MidnightReceiver.ACTION_MIDNIGHT_TICK) {
                throw java.io.IOException("database unavailable")
            }
            fail("The detail read failure must stay observable")
        } catch (expected: java.io.IOException) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notification = manager.activeNotifications.single { it.id == 2001 }.notification
            val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
            assertTrue("Expected the first day of Farvardin, actual title=$title", title.contains("۱ فروردین"))
            assertEquals(JalaliDate(1406, 1, 1).toJdn(), notification.extras.getLong(PersistentNotificationHelper.EXTRA_DATE_JDN))
            assertEquals(com.soh3il.core.designsystem.R.drawable.ic_stat_day_1, notification.smallIcon.resId)
            val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms
            val nextTick = JalaliDate(1406, 1, 2).toEpochMillis(0, 0, 5)
            assertTrue("Expected next tick $nextTick, scheduled ${alarms.map { it.triggerAtMs }}", alarms.any { it.triggerAtMs == nextTick })
        }
    }

    @Test fun disabledDateIsNotResurrectedByARefresh() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, false)
        PersistentNotificationHelper.updateNotification(context, null)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(manager.activeNotifications.none { it.id == 2001 })
    }

    @Test fun screenUnlockRecoversAMissingDateWithoutOpeningTheActivity() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        com.soh3il.core.scheduler.DateStatusRecovery.install(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(2001)
        val signal = Intent(Intent.ACTION_USER_PRESENT)
        val receivers = registeredReceivers(context, signal)
        assertTrue(receivers.isNotEmpty())
        receivers.forEach { it.onReceive(context, signal) }
        val deadline = System.nanoTime() + 2_000_000_000L
        while (manager.activeNotifications.none { it.id == 2001 } && System.nanoTime() < deadline) Thread.sleep(10)
        assertTrue(manager.activeNotifications.any { it.id == 2001 })
    }

    @Test fun statusResourcesExistForEveryPossibleSolarDay() {
        val context = RuntimeEnvironment.getApplication()
        for (day in 1..31) assertTrue("Missing status icon for day $day",
            context.resources.getIdentifier("ic_stat_day_$day", "drawable", context.packageName) != 0)
    }
    @Test fun slowOlderRolloverCannotOverwriteNewerReminderSummary() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        val today = JalaliDate.now()
        val oldReminder = com.soh3il.core.model.Reminder(id = 991, title = "old",
            jalaliYear = today.year, jalaliMonth = today.month, jalaliDay = today.day, hour = 10, minute = 0)
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        val release = kotlinx.coroutines.CompletableDeferred<Unit>()
        val work = async(kotlinx.coroutines.Dispatchers.Default) {
            MidnightReceiver.refreshNow(context, MidnightReceiver.ACTION_MIDNIGHT_TICK) {
                started.complete(Unit); release.await(); listOf(oldReminder)
            }
        }
        started.await()
        PersistentNotificationHelper.updateNotification(context, emptyList())
        release.complete(Unit)
        work.await()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val n = manager.activeNotifications.single { it.id == 2001 }.notification
        val lines = n.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty().joinToString(" ")
        assertTrue(lines.contains("بدون یادآور"))
    }

    @Test fun startupHealsAStaleButSinglyEnabledLiveIcon() {
        val context = RuntimeEnvironment.getApplication()
        SystemClock.setCurrentTimeMillis(JalaliDate(1405, 8, 24).toEpochMillis(10))
        UserPreferences.setLiveIconEnabled(context, true)
        val pm = context.packageManager
        val old = android.content.ComponentName(context.packageName, "com.soh3il.calendar.Day23")
        val current = android.content.ComponentName(context.packageName, "com.soh3il.calendar.Day24")
        val default = android.content.ComponentName(context.packageName, "com.soh3il.calendar.DefaultLauncherAlias")
        pm.setComponentEnabledSetting(old, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(current, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(default, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
        com.soh3il.core.scheduler.LiveIconHelper.validateAndHealLauncherAliases(context)
        assertEquals(android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(current))
        assertEquals(android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(old))
    }

    @Test fun persistentNotificationUsesNoClearSilentDefaultChannelAndSystemOwnedPosting() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        PersistentNotificationHelper.updateNotification(context, emptyList())

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = manager.getNotificationChannel(PersistentNotificationHelper.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        assertNull(channel.sound)
        assertFalse(channel.shouldVibrate())
        assertEquals(Notification.VISIBILITY_PUBLIC, channel.lockscreenVisibility)

        val notification = manager.activeNotifications.single { it.id == PersistentNotificationHelper.NOTIFICATION_ID }.notification
        assertTrue((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        assertTrue((notification.flags and Notification.FLAG_NO_CLEAR) != 0)
        assertNotNull(notification.deleteIntent)
        assertEquals(PersistentNotificationHelper.CHANNEL_ID, notification.channelId)
    }

    @Test fun legacyChannelMigrationUpgradesNormalAndRespectsBlockedChannel() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        manager.deleteNotificationChannel(PersistentNotificationHelper.CHANNEL_ID)
        manager.createNotificationChannel(
            NotificationChannel("persistent_date_channel", "old", NotificationManager.IMPORTANCE_LOW)
        )
        PersistentNotificationHelper.createNotificationChannel(context)
        assertNull(manager.getNotificationChannel("persistent_date_channel"))
        assertEquals(
            NotificationManager.IMPORTANCE_DEFAULT,
            manager.getNotificationChannel(PersistentNotificationHelper.CHANNEL_ID).importance
        )

        manager.deleteNotificationChannel(PersistentNotificationHelper.CHANNEL_ID)
        manager.createNotificationChannel(
            NotificationChannel("persistent_date_channel", "old", NotificationManager.IMPORTANCE_NONE)
        )
        PersistentNotificationHelper.createNotificationChannel(context)
        assertEquals(
            NotificationManager.IMPORTANCE_NONE,
            manager.getNotificationChannel(PersistentNotificationHelper.CHANNEL_ID).importance
        )
    }

    @Test fun dismissedPersistentNotificationRestoresWhenEnabledEvenDuringQuietHoursAndStaysOffWhenDisabled(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        UserPreferences.setQuietHoursEnabled(context, true)
        UserPreferences.setQuietStartMinute(context, 0)
        UserPreferences.setQuietEndMinute(context, 23 * 60 + 59)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(PersistentNotificationHelper.NOTIFICATION_ID)
        MidnightReceiver.refreshNow(context, MidnightReceiver.ACTION_NOTIFICATION_DISMISSED) { emptyList() }
        assertNotNull(manager.activeNotifications.firstOrNull { it.id == PersistentNotificationHelper.NOTIFICATION_ID })

        UserPreferences.setPersistentNotificationEnabled(context, false)
        manager.cancel(PersistentNotificationHelper.NOTIFICATION_ID)
        MidnightReceiver.refreshNow(context, MidnightReceiver.ACTION_NOTIFICATION_DISMISSED) { emptyList() }
        assertTrue(manager.activeNotifications.none { it.id == PersistentNotificationHelper.NOTIFICATION_ID })
    }

    @Test fun persistentNotificationArmsAndCancelsTheSweepAlarm() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        PersistentNotificationHelper.updateNotification(context, emptyList())

        val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
        fun sweepAlarms() = alarms.scheduledAlarms.filter {
            it.broadcastIntent.action == MidnightReceiver.ACTION_NOTIFICATION_SWEEP
        }
        assertTrue(sweepAlarms().isNotEmpty())

        PersistentNotificationHelper.cancelNotification(context)
        assertTrue(sweepAlarms().isEmpty())
    }

    @Test fun notificationStaysSystemOwnedAndSweepRecoversMissingNotification(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)

        PersistentNotificationHelper.updateNotification(context, emptyList())
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val posted = manager.activeNotifications.first { it.id == PersistentNotificationHelper.NOTIFICATION_ID }.notification
        assertEquals(JalaliDate.now().toJdn(), posted.extras.getLong(PersistentNotificationHelper.EXTRA_DATE_JDN))
        assertTrue((posted.flags and Notification.FLAG_NO_CLEAR) != 0)
        assertNotNull(posted.deleteIntent)
        // An FGS-owned notification is deleted together with its service when Android or an OEM
        // battery manager kills the background process, which is the reported disappearance.
        assertEquals(0, posted.flags and Notification.FLAG_FOREGROUND_SERVICE)

        manager.cancel(PersistentNotificationHelper.NOTIFICATION_ID)
        MidnightReceiver.refreshNow(context, MidnightReceiver.ACTION_NOTIFICATION_SWEEP) { emptyList() }
        assertNotNull(manager.activeNotifications.firstOrNull { it.id == PersistentNotificationHelper.NOTIFICATION_ID })

        UserPreferences.setPersistentNotificationEnabled(context, false)
        manager.cancel(PersistentNotificationHelper.NOTIFICATION_ID)
        MidnightReceiver.refreshNow(context, MidnightReceiver.ACTION_NOTIFICATION_SWEEP) { emptyList() }
        assertTrue(manager.activeNotifications.none { it.id == PersistentNotificationHelper.NOTIFICATION_ID })
    }

    @Test fun powerSaveAndDndChangesRecoverMissingPersistentNotification() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        UserPreferences.setPersistentNotificationEnabled(context, true)
        com.soh3il.core.scheduler.DateStatusRecovery.install(context)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            PowerManager.ACTION_POWER_SAVE_MODE_CHANGED,
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED
        ).forEach { action ->
            manager.cancel(PersistentNotificationHelper.NOTIFICATION_ID)
            val signal = Intent(action)
            registeredReceivers(context, signal).forEach { it.onReceive(context, signal) }
            val deadline = System.nanoTime() + 2_000_000_000L
            while (manager.activeNotifications.none { it.id == PersistentNotificationHelper.NOTIFICATION_ID } && System.nanoTime() < deadline) {
                Thread.sleep(10)
            }
            assertTrue("Missing notification after $action", manager.activeNotifications.any { it.id == PersistentNotificationHelper.NOTIFICATION_ID })
        }
    }


    @Test fun deviceZoneIsReloadedBeforeSchedulingMidnight() = runBlocking {
        val old = TimeZone.getDefault()
        val previous = CalendarTimeZone.current
        val context = RuntimeEnvironment.getApplication()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            CalendarTimeZone.current = CalendarTimeZone.TEHRAN
            SystemClock.setCurrentTimeMillis(Instant.parse("2026-11-15T19:00:00Z").toEpochMilli())
            for ((mode, expected) in listOf("DEVICE" to "2026-11-16T00:00:05Z", "TEHRAN" to "2026-11-15T20:30:05Z")) {
                UserPreferences.setCalendarZone(context, mode)
                MidnightReceiver.refreshNow(context, Intent.ACTION_TIMEZONE_CHANGED) { emptyList() }
                val alarm = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms.single {
                    it.broadcastIntent.action == MidnightReceiver.ACTION_MIDNIGHT_TICK
                }
                assertEquals(Instant.parse(expected).toEpochMilli(), alarm.triggerAtMs)
            }
        } finally {
            TimeZone.setDefault(old)
            CalendarTimeZone.current = previous
            UserPreferences.setCalendarZone(context, "DEVICE")
        }
    }

}
