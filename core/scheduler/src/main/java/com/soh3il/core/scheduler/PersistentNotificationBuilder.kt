package com.soh3il.core.scheduler

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.DateConverter
import com.soh3il.core.jalali.IranianHolidays
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.jalali.matchesDate
import com.soh3il.core.model.Reminder

internal object PersistentNotificationBuilder {

    private val GREGORIAN_MONTHS_FA = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
    )

    private val HIJRI_MONTHS_FA = listOf(
        "محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی",
        "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان",
        "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه"
    )

    fun build(
        context: Context,
        reminders: List<Reminder>?,
        summaryUnavailable: Boolean = false
    ): Notification {
        val today = JalaliDate.now()
        val rlm = "\u200F" // نویسه اجباری راست‌چین یونیکد (Right-To-Left Mark)

        val fullTitle = "$rlm${today.dayOfWeekNameFa}، ${today.day.toPersianDigits()} ${today.monthNameFa} ${today.year.toPersianDigits()}"

        // Gregorian & Hijri equivalent
        val conv = DateConverter.fromJalali(today.year, today.month, today.day)
        val gregStr = "${conv.gregorian.dayOfMonth.toPersianDigits()} ${GREGORIAN_MONTHS_FA.getOrElse(conv.gregorian.monthValue - 1) { "" }} ${conv.gregorian.year.toPersianDigits()}"
        val hijriStr = if (conv.hijriYear > 0) {
            "${conv.hijriDay.toPersianDigits()} ${HIJRI_MONTHS_FA.getOrElse(conv.hijriMonth - 1) { "" }} ${conv.hijriYear.toPersianDigits()}"
        } else null

        // Occasions for today
        val todayStr = today.format("YYYY-MM-DD")
        val occasions = IranianHolidays.getOccasionsForMonth(today.year, today.month)
            .filter { it.jalaliDate == todayStr }

        // Today's active reminders count (including recurring reminders)
        val todayRemindersCount = reminders?.count { it.matchesDate(today) }

        // در نمای بزرگ (InboxStyle) خط جلالی تکراری حذف می‌شود؛ عنوان بزرگ همان تاریخ جلالی است.
        val showGregorian = UserPreferences.isPersistentGregorianEnabled(context)
        val showHijri = UserPreferences.isPersistentHijriEnabled(context)
        val lineGregorian = if (showGregorian) {
            "${rlm}تقویم میلادی: $gregStr"
        } else null
        val lineHijri = if (showHijri && hijriStr != null) {
            "${rlm}تقویم هجری قمری محاسباتی: $hijriStr"
        } else null

        // خط مناسبت‌ها فقط وقتی مناسبت واقعی وجود دارد نمایش داده می‌شود (کاهش نویز).
        val lunarIncomplete = !IranianHolidays.hasOfficialLunarHolidays(today.year)
        val lineOccasions = if (occasions.isNotEmpty()) {
            "${rlm}رویدادها: " + occasions.joinToString("، ") { it.titleFa } +
                if (lunarIncomplete) " (اطلاعات قمری ناقص است)" else ""
        } else {
            null
        }

        val lineReminders = if (todayRemindersCount == null) {
            if (summaryUnavailable) "${rlm}یادآورها: خواندن اطلاعات ممکن نشد" else "${rlm}یادآورها: در حال بررسی"
        } else if (todayRemindersCount > 0) {
            "${rlm}یادآورها: ${todayRemindersCount.toPersianDigits()} یادآور برای امروز"
        } else {
            "${rlm}یادآورها: بدون یادآور برای امروز"
        }

        val notificationLines = listOfNotNull(
            lineGregorian,
            lineHijri,
            lineOccasions,
            lineReminders
        )

        // خلاصه فشرده جهت نمایش در حالت تک‌خطی اعلان (کاملاً راست‌چین با RLM)
        val dateParts = buildList {
            add("${today.day.toPersianDigits()} ${today.monthNameFa}")
            if (showGregorian) {
                add("${conv.gregorian.dayOfMonth.toPersianDigits()} ${GREGORIAN_MONTHS_FA.getOrElse(conv.gregorian.monthValue - 1) { "" }}")
            }
            if (showHijri && conv.hijriYear > 0) {
                add("${conv.hijriDay.toPersianDigits()} ${HIJRI_MONTHS_FA.getOrElse(conv.hijriMonth - 1) { "" }}")
            }
        }
        val shortSummary = rlm + dateParts.joinToString(" • ")

        // Content intent (explicitly opens MainActivity)
        val launchIntent = Intent().setClassName(
            context,
            "com.soh3il.calendar.MainActivity"
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action intent for "+ یادآور جدید" (explicitly opens MainActivity)
        val addReminderIntent = Intent().setClassName(
            context,
            "com.soh3il.calendar.MainActivity"
        ).apply {
            action = PersistentNotificationHelper.ACTION_OPEN_ADD_REMINDER
            putExtra(PersistentNotificationHelper.EXTRA_OPEN_ADD_REMINDER, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val addReminderPendingIntent = PendingIntent.getActivity(
            context,
            1,
            addReminderIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Delete intent: triggers automatic restoration if swiped away while enabled
        val deleteIntent = Intent(context, MidnightReceiver::class.java).apply {
            action = MidnightReceiver.ACTION_NOTIFICATION_DISMISSED
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            context,
            2002,
            deleteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // The system may display the main small icon on the lock screen or AOD
        // even when it uses a publicVersion for the notification contents.
        val showOnLockscreen = UserPreferences.isLockscreenCalendarEnabled(context)
        val dynamicIconEnabled = UserPreferences.isDynamicNotificationIconEnabled(context)
        val smallIconRes = if (showOnLockscreen && dynamicIconEnabled) {
            DateNotificationAssets.getDayDrawableRes(today.day)
        } else {
            com.soh3il.core.designsystem.R.drawable.ic_stat_calendar
        }
        val builder = NotificationCompat.Builder(context, PersistentNotificationHelper.CHANNEL_ID)
            .addExtras(
                Bundle().apply {
                    putLong(PersistentNotificationHelper.EXTRA_DATE_JDN, today.toJdn())
                    putBoolean(PersistentNotificationHelper.EXTRA_LOCKSCREEN_ENABLED, showOnLockscreen)
                    putBoolean(PersistentNotificationHelper.EXTRA_DYNAMIC_ICON_ENABLED, dynamicIconEnabled)
                }
            )
            .setContentTitle(fullTitle)
            .setContentText(shortSummary)
            .setStyle(
                NotificationCompat.InboxStyle()
                    .setSummaryText(null)
                    .setBigContentTitle(fullTitle)
                    .also { style -> notificationLines.forEach(style::addLine) }
            )
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(
                if (showOnLockscreen) {
                    NotificationCompat.VISIBILITY_PUBLIC
                } else {
                    NotificationCompat.VISIBILITY_PRIVATE
                }
            )
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(deletePendingIntent)
            .addAction(com.soh3il.core.designsystem.R.drawable.ic_action_add_reminder, "افزودن یادآور", addReminderPendingIntent)

        // تنظیم تضمینی آیکون روز در نوار وضعیت با شناسه منبع استاندارد اندروید
        builder.setSmallIcon(smallIconRes)

        // نمایش بَدج گرافیکی تقویم امروز بجای آیکون پیش‌فرض برنامه در بدنه اعلان
        val dateBadgeBitmap = DateNotificationAssets.createDateBadgeBitmap(context, today)
        builder.setLargeIcon(dateBadgeBitmap)

        val publicVersion = NotificationCompat.Builder(context, PersistentNotificationHelper.CHANNEL_ID)
            .setSmallIcon(if (showOnLockscreen) smallIconRes else com.soh3il.core.designsystem.R.drawable.ic_stat_calendar)
            .apply { if (showOnLockscreen) setLargeIcon(dateBadgeBitmap) }
            .setContentTitle(if (showOnLockscreen) fullTitle else null)
            .setContentText(if (showOnLockscreen) shortSummary else "محتوای تقویم پنهان است")
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
        publicVersion.flags = publicVersion.flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
        builder.setPublicVersion(publicVersion)

        val notification = builder.build()
        notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
        return notification
    }

}
