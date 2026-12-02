package com.soh3il.core.scheduler

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.matchesDate
import com.soh3il.core.model.Reminder
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object PersistentNotificationHelper {

    private const val LEGACY_CHANNEL_ID = "persistent_date_channel"
    const val CHANNEL_ID = "persistent_date_channel_v2"
    private const val CHANNEL_NAME = "نوار اعلان دائمی تاریخ"
    const val NOTIFICATION_ID = 2001
    const val EXTRA_DATE_JDN = "soh3il.date.jdn"
    const val EXTRA_LOCKSCREEN_ENABLED = "soh3il.date.lockscreen_enabled"
    const val EXTRA_DYNAMIC_ICON_ENABLED = "soh3il.date.dynamic_icon_enabled"
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val renderLock = Any()
    private var generation = 0L
    @Volatile
    private var lastKnownReminders: List<Reminder>? = null
    const val EXTRA_OPEN_ADD_REMINDER = "extra_open_add_reminder"
    const val ACTION_OPEN_ADD_REMINDER = "com.soh3il.calendar.action.OPEN_ADD_REMINDER"

    fun createNotificationChannel(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
        val legacy = notificationManager.getNotificationChannel(LEGACY_CHANNEL_ID)
        val legacyBlocked = legacy != null && legacy.importance == NotificationManager.IMPORTANCE_NONE
        if (existing == null && legacyBlocked) {
            // Respect explicit system-level channel block from earlier versions.
            val blockedChannel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_NONE
            ).apply {
                description = "نمایش پیوسته تاریخ روز خورشیدی و رویدادها در نوار وضعیت، صفحه قفل و AOD"
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(blockedChannel)
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            return
        }
        if (legacy != null) {
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        }
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "نمایش پیوسته تاریخ روز خورشیدی و رویدادها در نوار وضعیت، صفحه قفل و AOD"
            setShowBadge(true)
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun updateNotification(context: Context, reminders: List<Reminder>?, summaryUnavailable: Boolean = false) {
        synchronized(renderLock) {
            generation++
            if (reminders != null && !summaryUnavailable) {
                lastKnownReminders = reminders
            }
            renderNotification(context, reminders, summaryUnavailable)
        }
    }

    fun hasCachedReminders(): Boolean = lastKnownReminders != null

    fun buildForegroundNotification(context: Context): Notification? {
        if (!UserPreferences.isPersistentNotificationEnabled(context)) return null
        createNotificationChannel(context)
        return PersistentNotificationBuilder.build(context, lastKnownReminders)
    }

    fun restoreIfMissing(context: Context) {
        if (!UserPreferences.isPersistentNotificationEnabled(context)) return
        if (needsRefresh(context)) {
            synchronized(renderLock) {
                if (needsRefresh(context)) {
                    renderNotification(context.applicationContext, lastKnownReminders)
                }
            }
            if (lastKnownReminders == null) {
                updateNotification(context)
            }
        }
    }

    fun repostCachedNotification(context: Context) {
        if (!UserPreferences.isPersistentNotificationEnabled(context)) return
        synchronized(renderLock) {
            renderNotification(context.applicationContext, lastKnownReminders)
        }
    }

    private fun renderNotification(context: Context, reminders: List<Reminder>?, summaryUnavailable: Boolean = false) {
        MidnightScheduler.scheduleMidnightAlarm(context)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (!UserPreferences.isPersistentNotificationEnabled(context)) {
            notificationManager.cancel(NOTIFICATION_ID)
            return
        }
        createNotificationChannel(context)
        if (!NotificationHelper.canPostNotifications(context, CHANNEL_ID)) {
            return
        }

        val notification = PersistentNotificationBuilder.build(context, reminders, summaryUnavailable)
        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (error: SecurityException) {
            Log.w("PersistentDate", "Date notification permission unavailable")
        }
    }

    /** A slow earlier database read must never overwrite a newer refresh. */
    fun beginRefresh(context: Context): Long = synchronized(renderLock) {
        generation++
        renderNotification(context.applicationContext, null)
        generation
    }

    fun finishRefresh(context: Context, ticket: Long, reminders: List<Reminder>?, unavailable: Boolean = false) {
        synchronized(renderLock) {
            if (ticket == generation) {
                if (reminders != null && !unavailable) {
                    lastKnownReminders = reminders
                }
                renderNotification(context.applicationContext, reminders, unavailable)
            }
        }
    }

    fun updateNotification(context: Context) {
        val app = context.applicationContext
        // Date and the next alarm must not depend on database availability.
        val ticket = beginRefresh(app)
        refreshScope.launch {
            try {
                withTimeout(8_500L) {
                    val db = com.soh3il.core.database.Soh3ilDatabase.getInstance(app)
                    val active = db.reminderDao().getAllActiveRemindersSync().map { it.toDomain() }
                    finishRefresh(app, ticket, active)
                }
            } catch (error: TimeoutCancellationException) {
                finishRefresh(app, ticket, null, unavailable = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("PersistentDate", "Reminder summary unavailable: ${error.javaClass.simpleName}")
                finishRefresh(app, ticket, null, unavailable = true)
            }
        }
    }

    fun needsRefresh(context: Context): Boolean {
        if (!UserPreferences.isPersistentNotificationEnabled(context)) return false
        createNotificationChannel(context)
        if (!NotificationHelper.canPostNotifications(context, CHANNEL_ID)) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val current = manager.activeNotifications.firstOrNull { it.id == NOTIFICATION_ID } ?: return true
        val notification = current.notification
        if (notification.extras?.getLong(EXTRA_DATE_JDN, Long.MIN_VALUE) != JalaliDate.now().toJdn()) return true
        if (notification.extras?.containsKey(EXTRA_LOCKSCREEN_ENABLED) != true ||
            notification.extras.getBoolean(EXTRA_LOCKSCREEN_ENABLED) != UserPreferences.isLockscreenCalendarEnabled(context)) return true
        if (notification.extras?.containsKey(EXTRA_DYNAMIC_ICON_ENABLED) != true ||
            notification.extras.getBoolean(EXTRA_DYNAMIC_ICON_ENABLED) != UserPreferences.isDynamicNotificationIconEnabled(context)) return true
        if (notification.channelId != CHANNEL_ID) return true
        if ((notification.flags and Notification.FLAG_NO_CLEAR) == 0) return true
        if (notification.deleteIntent == null) return true
        return false
    }

    fun cancelNotification(context: Context) {
        synchronized(renderLock) {
            generation++
            lastKnownReminders = null
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(NOTIFICATION_ID)
        }
    }
}
