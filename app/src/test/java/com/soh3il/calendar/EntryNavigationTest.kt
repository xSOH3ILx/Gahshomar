package com.soh3il.calendar

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performScrollTo
import com.soh3il.core.jalali.JalaliDate
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import com.soh3il.core.designsystem.utils.toPersianDigits
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithText
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.database.entity.ReminderEntity
import com.soh3il.core.model.Reminder
import com.soh3il.core.scheduler.NotificationHelper
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter.from
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"])
class EntryNavigationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var controller: ActivityController<MainActivity>
    private val activity get() = controller.get()

    @Before fun launchActivity() { controller = Robolectric.buildActivity(MainActivity::class.java).setup().visible() }
    @After fun closeActivity() { controller.pause().stop().destroy() }

    private fun deliver(intent: Intent) = compose.runOnUiThread {
        ReflectionHelpers.callInstanceMethod<Void>(activity, "onNewIntent", from(Intent::class.java, intent))
    }

    @Test(timeout = 60_000) fun converterShortcutOpensTheConverterDialog() {
        deliver(Intent().putExtra("extra_action", "OPEN_CONVERTER"))
        assertConverterIsOpen()
        compose.onNodeWithText("بستن").performClick()
        controller.recreate()
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    private fun assertConverterIsOpen() {
        compose.onNode(isDialog() and hasAnyDescendant(hasText("مبدل پیشرفته تاریخ"))).assertIsDisplayed()
    }

    @Test(timeout = 60_000) fun coldConverterShortcutOpensTheConverterDialog() {
        controller.pause().stop().destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java,
            Intent(activity, MainActivity::class.java).putExtra("extra_action", "OPEN_CONVERTER")).setup().visible()
        assertConverterIsOpen()
    }

    @Test(timeout = 60_000) fun openConverterSurvivesActivityRecreation() {
        deliver(Intent().putExtra("extra_action", "OPEN_CONVERTER"))
        assertConverterIsOpen()
        controller.recreate()
        assertConverterIsOpen()
    }

    @Test(timeout = 60_000) fun tappingReminderNotificationOpensThatReminderForEditing() { openReminder(cold = false) }
    @Test(timeout = 60_000) fun coldNotificationTapOpensThatReminderForEditing() { openReminder(cold = true) }

    @Test(timeout = 60_000) fun missingNotificationTargetShowsAnExplanationWithoutOpeningABlankEditor() {
        deliver(Intent().putExtra(NotificationHelper.EXTRA_REMINDER_ID, Long.MAX_VALUE))
        compose.waitUntil(timeoutMillis = 5_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            ShadowToast.getTextOfLatestToast() == "این یادآور دیگر در برنامه نیست"
        }
        org.junit.Assert.assertEquals("این یادآور دیگر در برنامه نیست", ShadowToast.getTextOfLatestToast())
        compose.onNodeWithText("ویرایش یادآور").assertDoesNotExist()
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun notificationNavigationLetsTheUserKeepAnUnsavedDraft() {
        compose.onNodeWithContentDescription("افزودن یادآور").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("عنوان یادآور").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("عنوان یادآور").performTextInput("پیش‌نویس محفوظ")
        val id = runBlocking { Soh3ilDatabase.getInstance(activity).reminderDao().insertReminder(ReminderEntity.fromDomain(
            Reminder(title = "target", jalaliYear = 1406, jalaliMonth = 1, jalaliDay = 2, hour = 9, minute = 0))) }
        deliver(Intent().putExtra(NotificationHelper.EXTRA_REMINDER_ID, id))
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("پیش‌نویس باز دارید").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("پیش‌نویس باز دارید").assertIsDisplayed()
        compose.onNodeWithText("ماندن در پیش‌نویس").performClick()
        compose.onNodeWithText("عنوان یادآور").assertTextContains("پیش‌نویس محفوظ")
    }

    private fun openReminder(cold: Boolean): Unit = runBlocking {
        val context = activity
        shadowOf(context.application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val id = Soh3ilDatabase.getInstance(context).reminderDao().insertReminder(ReminderEntity.fromDomain(
            Reminder(title = "notification navigation fixture", jalaliYear = 1406, jalaliMonth = 1,
                jalaliDay = 1, hour = 9, minute = 0)))
        NotificationHelper.showReminderNotification(context, id, "fixture", "")
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = shadowOf(manager.activeNotifications.single { it.tag != null }.notification.contentIntent).savedIntent
        if (cold) {
            controller.pause().stop().destroy()
            controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup().visible()
        } else deliver(intent)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("ویرایش یادآور").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("ویرایش یادآور").assertIsDisplayed()
        compose.onNodeWithText("notification navigation fixture").assertIsDisplayed()
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun dailySlotSavesTomorrowAndOpensForEditing() {
        val tomorrow = JalaliDate.now().plusDays(1)
        compose.onNodeWithText("روزانه").performClick()
        compose.onNodeWithContentDescription("روز بعد").performClick()
        compose.onNodeWithContentDescription("افزودن رویداد ساعت ۱۰:۰۰").performClick()
        compose.onNodeWithText("ساعت ۱۰:۰۰").assertExists()
        compose.onNodeWithText("عنوان یادآور").performTextInput("جلسهٔ فردا")
        controller.recreate()
        compose.onNodeWithText("عنوان یادآور").assertTextContains("جلسهٔ فردا")
        compose.onNodeWithText("ساعت ۱۰:۰۰").assertExists()
        compose.onNodeWithText("ثبت و زمان‌بندی یادآور").assertIsDisplayed().performClick()
        val dao = Soh3ilDatabase.getInstance(activity).reminderDao()
        compose.waitUntil(5_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            runBlocking { dao.getAllRemindersSync().any { it.title == "جلسهٔ فردا" } }
        }
        val row = runBlocking { dao.getAllRemindersSync().single { it.title == "جلسهٔ فردا" } }
        org.junit.Assert.assertEquals(tomorrow, JalaliDate(row.jalaliYear, row.jalaliMonth, row.jalaliDay))
        org.junit.Assert.assertEquals(10, row.hour)
        org.junit.Assert.assertEquals(0, row.minute)
        org.junit.Assert.assertTrue(row.isEnabled)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("عنوان یادآور").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText("جلسهٔ فردا").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("جلسهٔ فردا").performClick()
        compose.onNodeWithText("ویرایش یادآور").assertExists()
        compose.onNodeWithText("ساعت ۱۰:۰۰").assertExists()
    }

    @Config(qualifiers = "w360dp-h740dp-mdpi")
    @Test(timeout = 60_000) fun lastChosenViewSurvivesColdLaunchAndWidgetNavigation() {
        fun relaunch() {
            closeActivity()
            launchActivity()
        }
        compose.onNodeWithText("ماهانه").assertIsSelected()
        compose.onNodeWithText("هفتگی").performClick()
        compose.onNodeWithContentDescription("هفته بعد").assertIsDisplayed()
        relaunch()
        compose.onNodeWithText("هفتگی").assertIsSelected()
        compose.onNodeWithContentDescription("هفته بعد").assertIsDisplayed()

        val target = com.soh3il.calendar.widget.WidgetDestination(JalaliDate.now().plusMonths(1))
        deliver(com.soh3il.calendar.widget.WidgetNavigation.intent(activity, 2, target))
        compose.onNodeWithText("ماهانه").assertIsSelected()
        compose.onNodeWithText("${target.date.monthNameFa} ${target.date.year.toPersianDigits()}").assertExists()
        relaunch()
        compose.onNodeWithText("هفتگی").assertIsSelected()
        compose.onNodeWithText("رویدادها").performClick()
        relaunch()
        compose.onNodeWithText("رویدادها").assertIsSelected()
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun selectionSurvivesWeekAndZoom() {
        compose.onNodeWithText("روزانه").performClick()
        compose.onNodeWithContentDescription("روز بعد").performClick()
        compose.onNodeWithContentDescription("انتخاب ساعت ۱۰:۰۰").performClick()
        compose.onNodeWithText("هفتگی").performClick()
        compose.onNodeWithContentDescription("بزرگ‌نمایی").performClick()
        compose.onNodeWithText("روزانه").performClick()
        compose.onNodeWithText("۱۰:۰۰ تا ۱۱:۰۰").assertIsDisplayed()
        compose.onNodeWithText("ثبت بازه").performClick()
        compose.onNodeWithText("ساعت ۱۰:۰۰").assertExists()
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun recurringWidgetShowsSelectedOccurrenceWithoutMovingAnchor() {
        val date = JalaliDate(1406, 1, 1)
        val reminder = Reminder(title = "هفتگی", jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day,
            hour = 9, minute = 0, recurrence = com.soh3il.core.model.RecurrenceRule(com.soh3il.core.model.RecurrenceType.DAILY))
        val dao = Soh3ilDatabase.getInstance(activity).reminderDao()
        val id = runBlocking { dao.insertReminder(ReminderEntity.fromDomain(reminder)) }
        val target = com.soh3il.calendar.widget.WidgetDestination(date.plusDays(7), reminderId = id)
        deliver(com.soh3il.calendar.widget.WidgetNavigation.intent(activity, 2, target))
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("نوبت ۱۴۰۶/۰۱/۰۸", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("شروع  ۱۴۰۶/۰۱/۰۱").assertExists()
        org.junit.Assert.assertEquals(1, runBlocking { dao.getAllRemindersSync().single { it.id == id }.jalaliDay })
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun typedPersianAndArabicTimesSaveExactRangeWithoutDragging() {
        compose.onNodeWithText("روزانه").performClick()
        compose.onNodeWithContentDescription("روز بعد").performClick()
        compose.onNodeWithContentDescription("افزودن رویداد ساعت ۱۰:۰۰").performClick()
        compose.onNodeWithText("عنوان یادآور").performTextInput("زمان دقیق")
        compose.onNodeWithText("شروع  ", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("سال/ماه/روز").performTextReplacement("۱۴۱۰/٠١/٠٥")
        compose.onNodeWithText("تأیید تاریخ").performScrollTo().performClick()
        fun enter(hour: String, minute: String) {
            compose.onNodeWithText("ساعت").performScrollTo().performTextReplacement(hour)
            compose.onNodeWithText("دقیقه").performTextReplacement(minute)
            compose.onNodeWithText("تایید زمان").performScrollTo().performClick()
        }
        compose.onNodeWithText("تغییر ساعت").performScrollTo().performClick()
        enter("۱۰", "۱۵")
        compose.onNodeWithText("تغییر پایان", substring = true).performScrollTo().performClick()
        enter("١١", "٣٠")
        compose.onNodeWithText("ثبت و زمان‌بندی یادآور").assertIsDisplayed().performClick()
        val dao = Soh3ilDatabase.getInstance(activity).reminderDao()
        compose.waitUntil(5_000) {
            runBlocking { dao.getAllRemindersSync().any { it.title == "زمان دقیق" } }
        }
        val row = runBlocking { dao.getAllRemindersSync().single { it.title == "زمان دقیق" } }
        org.junit.Assert.assertEquals(JalaliDate(1410, 1, 5), JalaliDate(row.jalaliYear, row.jalaliMonth, row.jalaliDay))
        org.junit.Assert.assertEquals(615, row.hour * 60 + row.minute)
        org.junit.Assert.assertEquals(75, row.durationMinutes)
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun agendaKeepsFarDateAcrossSearchAndRecreation() {
        val date = JalaliDate.now().plusMonths(6)
        deliver(com.soh3il.calendar.widget.WidgetNavigation.intent(activity, 2,
            com.soh3il.calendar.widget.WidgetDestination(date)))
        compose.onNodeWithText("رویدادها").performClick()
        val label = "${date.dayOfWeekNameFa}، ${date.day.toPersianDigits()} ${date.monthNameFa}"
        fun checkDate() {
            compose.waitUntil(5_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        checkDate()
        compose.onNode(hasSetTextAction()).performTextInput("جستجوی دور")
        compose.onNodeWithContentDescription("پاک کردن").performClick()
        checkDate()
        controller.recreate()
        checkDate()
        compose.onNodeWithText(label).performClick()
        compose.onNodeWithContentDescription("روز بعد").assertIsDisplayed()
    }

    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @Test(timeout = 60_000) fun draggingTheSelectionMovesItAndItsBottomHandleResizesIt() {
        compose.onNodeWithText("روزانه").performClick()
        compose.onNodeWithContentDescription("انتخاب ساعت ۱۰:۰۰").performClick()
        val block = compose.onNodeWithContentDescription("بازهٔ انتخابی")
        block.performTouchInput {
            val delta = Offset(0f, height * .60f)
            swipe(center, center + delta, 320)
        }
        compose.onNodeWithText("۱۰:۳۰ تا ۱۱:۳۰").assertIsDisplayed()
        block.performTouchInput {
            val bottom = Offset(center.x, height * .92f)
            swipe(bottom, bottom + Offset(0f, height * .35f), 320)
        }
        compose.onNodeWithText("۱۰:۳۰ تا ۱۱:۴۵").assertIsDisplayed()
    }
}
