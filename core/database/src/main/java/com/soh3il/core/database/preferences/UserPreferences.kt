package com.soh3il.core.database.preferences

import android.content.Context
import androidx.core.content.edit
import android.content.SharedPreferences
import com.soh3il.core.model.AppTheme
import com.soh3il.core.model.CalendarMode

object UserPreferences {
    private const val PREFS_NAME = "soh3il_user_preferences"
    private const val KEY_CALENDAR_MODE = "pref_calendar_mode"
    private const val KEY_THEME = "pref_theme"
    private const val KEY_AMOLED = "pref_amoled"
    private const val KEY_NOTIFICATION_SOUND_URI = "pref_sound_uri"
    private const val KEY_NOTIFICATION_SOUND_TITLE = "pref_sound_title"
    private const val KEY_NOTIFICATION_SOUND_SILENT = "pref_sound_silent"
    private const val KEY_NOTIFICATION_CHANNEL_REVISION = "pref_sound_channel_revision"
    private const val KEY_PERSISTENT_NOTIFICATION = "pref_persistent_notification"
    private const val KEY_LIVE_ICON = "pref_live_icon"
    private const val KEY_LOCKSCREEN_CALENDAR = "pref_lockscreen_calendar"
    private const val KEY_PERSISTENT_GREGORIAN = "pref_persistent_gregorian"
    private const val KEY_PERSISTENT_HIJRI = "pref_persistent_hijri"
    private const val KEY_CONTACT_BIRTHDAYS = "pref_contact_birthdays"
    private const val KEY_BIRTH_JDN = "pref_birth_jdn"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getCalendarMode(context: Context): CalendarMode {
        val name = getPrefs(context).getString(KEY_CALENDAR_MODE, null)
        return CalendarMode.entries.firstOrNull { it.name == name } ?: CalendarMode.MONTH
    }

    fun setCalendarMode(context: Context, mode: CalendarMode): Boolean {
        if (getCalendarMode(context) == mode) return false
        getPrefs(context).edit { putString(KEY_CALENDAR_MODE, mode.name) }
        return true
    }

    fun getTheme(context: Context): AppTheme {
        val name = getPrefs(context).getString(KEY_THEME, AppTheme.SYSTEM.name)
        return try {
            AppTheme.valueOf(name ?: AppTheme.SYSTEM.name)
        } catch (e: Exception) {
            android.util.Log.w("UserPreferences", "unknown theme name '$name'; falling back to SYSTEM", e)
            AppTheme.SYSTEM
        }
    }

    fun setTheme(context: Context, theme: AppTheme) {
        getPrefs(context).edit { putString(KEY_THEME, theme.name) }
    }

    fun isAmoled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_AMOLED, false)
    }

    fun setAmoled(context: Context, isAmoled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_AMOLED, isAmoled) }
    }

    fun getNotificationSoundUri(context: Context): String? {
        return getPrefs(context).getString(KEY_NOTIFICATION_SOUND_URI, null)
    }

    fun getNotificationSoundTitle(context: Context): String {
        return getPrefs(context).getString(KEY_NOTIFICATION_SOUND_TITLE, "پیش‌فرض سیستم") ?: "پیش‌فرض سیستم"
    }

    fun setNotificationSound(context: Context, uri: String?, title: String) {
        getPrefs(context).edit {
            putString(KEY_NOTIFICATION_SOUND_URI, uri)
            putString(KEY_NOTIFICATION_SOUND_TITLE, title)
            putBoolean(KEY_NOTIFICATION_SOUND_SILENT, uri == null)
        }
    }

    fun isNotificationSoundSilent(context: Context): Boolean = getPrefs(context).getBoolean(
        KEY_NOTIFICATION_SOUND_SILENT, getNotificationSoundTitle(context) == "بی‌صدا")

    fun getNotificationChannelRevision(context: Context): Long =
        getPrefs(context).getLong(KEY_NOTIFICATION_CHANNEL_REVISION, 0L)

    fun setNotificationChannelRevision(context: Context, revision: Long) {
        getPrefs(context).edit { putLong(KEY_NOTIFICATION_CHANNEL_REVISION, revision) }
    }

    fun isPersistentNotificationEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_PERSISTENT_NOTIFICATION, true)
    }

    fun setPersistentNotificationEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_PERSISTENT_NOTIFICATION, enabled) }
    }

    fun isLiveIconEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_LIVE_ICON, true)
    }

    fun setLiveIconEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_LIVE_ICON, enabled) }
    }

    fun isDynamicNotificationIconEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean("pref_dynamic_notif_icon", true)
    }

    fun setDynamicNotificationIconEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean("pref_dynamic_notif_icon", enabled) }
    }

    fun isLockscreenCalendarEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_LOCKSCREEN_CALENDAR, true)

    fun setLockscreenCalendarEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_LOCKSCREEN_CALENDAR, enabled) }
    }

    fun isPersistentGregorianEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_PERSISTENT_GREGORIAN, true)

    fun setPersistentGregorianEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_PERSISTENT_GREGORIAN, enabled) }
    }

    fun isPersistentHijriEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_PERSISTENT_HIJRI, true)

    fun setPersistentHijriEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_PERSISTENT_HIJRI, enabled) }
    }

    fun isContactBirthdaysEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_CONTACT_BIRTHDAYS, false)

    fun setContactBirthdaysEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_CONTACT_BIRTHDAYS, enabled) }
    }

    /** Jalali day number of the user's birth date, or null when not set. */
    fun getBirthJdn(context: Context): Long? =
        getPrefs(context).getLong(KEY_BIRTH_JDN, 0L).takeIf { it != 0L }

    fun setBirthJdn(context: Context, jdn: Long?) {
        getPrefs(context).edit {
            if (jdn == null) remove(KEY_BIRTH_JDN) else putLong(KEY_BIRTH_JDN, jdn)
        }
    }

    private const val KEY_SNOOZE_MINUTES = "pref_snooze_minutes"
    private const val KEY_DEFAULT_REMINDER_MINUTES = "pref_default_reminder_minutes"
    private const val KEY_QUIET_HOURS_ENABLED = "pref_quiet_hours_enabled"
    private const val KEY_QUIET_START_MINUTE = "pref_quiet_start_minute"
    private const val KEY_QUIET_END_MINUTE = "pref_quiet_end_minute"
    private const val KEY_AUTO_BACKUP_ENABLED = "pref_auto_backup_enabled"
    private const val KEY_AUTO_BACKUP_LAST = "pref_auto_backup_last"
    private const val KEY_WIDGET_THEME = "pref_widget_theme"
    private const val KEY_CALENDAR_ZONE = "pref_calendar_zone"

    val SNOOZE_OPTIONS_MINUTES = listOf(5, 10, 15, 30, 60)

    fun getSnoozeMinutes(context: Context): Int =
        getPrefs(context).getInt(KEY_SNOOZE_MINUTES, 10)

    fun setSnoozeMinutes(context: Context, minutes: Int) {
        getPrefs(context).edit { putInt(KEY_SNOOZE_MINUTES, minutes) }
    }

    val DEFAULT_REMINDER_OPTIONS_MINUTES = listOf(-1, 0, 5, 10, 15, 30, 60)

    fun getDefaultReminderMinutes(context: Context): Int =
        getPrefs(context).getInt(KEY_DEFAULT_REMINDER_MINUTES, -1)

    fun setDefaultReminderMinutes(context: Context, minutes: Int) {
        getPrefs(context).edit { putInt(KEY_DEFAULT_REMINDER_MINUTES, minutes) }
    }

    fun isQuietHoursEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_QUIET_HOURS_ENABLED, false)

    fun setQuietHoursEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_QUIET_HOURS_ENABLED, enabled) }
    }

    fun getQuietStartMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_QUIET_START_MINUTE, 22 * 60)

    fun setQuietStartMinute(context: Context, minuteOfDay: Int) {
        getPrefs(context).edit { putInt(KEY_QUIET_START_MINUTE, minuteOfDay) }
    }

    fun getQuietEndMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_QUIET_END_MINUTE, 7 * 60)

    fun setQuietEndMinute(context: Context, minuteOfDay: Int) {
        getPrefs(context).edit { putInt(KEY_QUIET_END_MINUTE, minuteOfDay) }
    }

    fun isAutoBackupEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_AUTO_BACKUP_ENABLED, false)

    fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled) }
    }

    fun getAutoBackupLastAt(context: Context): Long =
        getPrefs(context).getLong(KEY_AUTO_BACKUP_LAST, 0L)

    fun setAutoBackupLastAt(context: Context, epochMillis: Long) {
        getPrefs(context).edit { putLong(KEY_AUTO_BACKUP_LAST, epochMillis) }
    }

    fun getCalendarZone(context: Context): String =
        getPrefs(context).getString(KEY_CALENDAR_ZONE, "DEVICE") ?: "DEVICE"

    fun setCalendarZone(context: Context, zone: String) {
        getPrefs(context).edit { putString(KEY_CALENDAR_ZONE, zone) }
    }

    fun getWidgetTheme(context: Context): String =
        getPrefs(context).getString(KEY_WIDGET_THEME, "SYSTEM") ?: "SYSTEM"

    fun setWidgetTheme(context: Context, themeName: String) {
        getPrefs(context).edit { putString(KEY_WIDGET_THEME, themeName) }
    }

    fun isQuietPeriodActive(context: Context, minuteOfDay: Int): Boolean {
        if (!isQuietHoursEnabled(context)) return false
        val start = getQuietStartMinute(context)
        val end = getQuietEndMinute(context)
        return if (start <= end) minuteOfDay in start until end else minuteOfDay >= start || minuteOfDay < end
    }
}
