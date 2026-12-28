package com.soh3il.calendar

import android.app.Application
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.soh3il.core.designsystem.components.FarsiNumberField
import com.soh3il.core.designsystem.theme.Soh3ilTheme
import com.soh3il.core.designsystem.utils.toEnglishDigits
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Occasion
import com.soh3il.core.model.Reminder
import com.soh3il.feature.calendar.BirthDateDialog
import com.soh3il.feature.calendar.CalendarScreen
import com.soh3il.feature.calendar.components.MonthGridView
import com.soh3il.feature.reminder.AddReminderSheet
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"])
class CalendarControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun mixedDigitsAllowInsertionInTheMiddleWithoutMovingTheCursorToTheEnd() {
        val state = TextFieldState()
        compose.setContent {
            Soh3ilTheme { FarsiNumberField(state, "سال", 4, Modifier.testTag("year")) }
        }
        val field = compose.onNodeWithTag("year")
        field.performTextReplacement("۱2٣")
        field.performTextInputSelection(TextRange(1))
        field.performTextInput("۴")
        compose.runOnIdle {
            Assert.assertEquals("1423", state.text.toString().toEnglishDigits())
            Assert.assertEquals(TextRange(2), state.selection)
        }
        field.performTextInput("۵")
        field.performTextReplacement("١-٢")
        compose.runOnIdle { Assert.assertEquals("1423", state.text.toString().toEnglishDigits()) }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun calendarModesFitInOneRowAtLargeFontScale() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Soh3ilTheme { CalendarScreen() }
            }
        }
        val heights = listOf("ماهانه", "روزانه", "هفتگی", "رویدادها").map {
            val bounds = compose.onNodeWithText(it).assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
            Assert.assertTrue(bounds.left >= 0.dp && bounds.right <= 320.dp)
            Assert.assertTrue(bounds.height < 64.dp)
            bounds.height
        }
        Assert.assertEquals(1, heights.distinct().size)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun largeEventDatesStackAndEndDateRemainsEditable() {
        // ModalBottomSheet has its own window, so scale Android resources for that window too.
        RuntimeEnvironment.setFontScale(1.5f)
        compose.setContent {
            Soh3ilTheme {
                AddReminderSheet(
                    initialDate = JalaliDate(1405, 8, 24), initialHour = 23, initialMinute = 30,
                    onDismiss = {}, onSaveReminder = {}
                )
            }
        }
        val start = compose.onNodeWithText("شروع  ۱۴۰۵/۰۸/۲۴").getUnclippedBoundsInRoot()
        val end = compose.onNodeWithText("پایان  ۱۴۰۵/۰۸/۲۵")
        val endBounds = end.getUnclippedBoundsInRoot()
        Assert.assertTrue("Date bounds $start, $endBounds", endBounds.top >= start.bottom)
        end.performScrollTo().performClick()
        compose.onNodeWithText("سال/ماه/روز").performTextReplacement("۱۴۰۵/۰۸/۲۶")
        compose.onNodeWithText("تأیید تاریخ").performScrollTo().performClick()
        compose.onNodeWithText("پایان  ۱۴۰۵/۰۸/۲۶").assertExists()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun narrowWeekShowsStartTimeAndKeepsTheFullRangeAccessible() {
        val date = JalaliDate.now()
        val first = Reminder(
            id = 1, title = "جلسه", jalaliYear = date.year, jalaliMonth = date.month,
            jalaliDay = date.day, hour = 9, minute = 15, durationMinutes = 75
        )
        val second = first.copy(id = 2, title = "تماس", minute = 45)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Soh3ilTheme { CalendarScreen(reminders = listOf(first, second)) }
            }
        }
        compose.onNodeWithText("هفتگی").performClick()
        compose.onNodeWithText("۰۹:۱۵").assertIsDisplayed()
        compose.onNodeWithContentDescription("جلسه، ۰۹:۱۵ تا ۱۰:۳۰", substring = true).assertIsDisplayed()
        compose.onNodeWithText("فهرست (۲)").performClick()
        compose.onNodeWithText("، تماس", substring = true).assertIsDisplayed()
    }

    @Test fun editBirthdayKeepsActualDay() {
        android.os.SystemClock.setCurrentTimeMillis(JalaliDate(1405, 1, 1).toEpochMillis(12))
        var date: Long? = null
        compose.setContent {
            Soh3ilTheme {
                BirthDateDialog(JalaliDate(1375, 7, 1).toJdn(), {}) { date = it }
            }
        }
        compose.onNodeWithTag("birth-2").performTextReplacement("۱۵")
        compose.onNodeWithText("۱۵ مهر ۱۳۷۵").assertExists()
        compose.onNodeWithText("ذخیره").assertIsEnabled().performClick()
        compose.runOnIdle { Assert.assertEquals(JalaliDate(1375, 7, 15).toJdn(), date) }
    }

    @Test fun sixRowsHaveAccessibleOfficialFridayAndReachableLastDay() {
        val first = (1..6).map { JalaliDate(1405, it, 1) }.first { it.dayOfWeek >= 6 }
        val friday = first.plusDays((7 - first.dayOfWeek).toLong())
        val holiday = Occasion("fixture", friday.format("YYYY-MM-DD"), "تعطیل", isHoliday = true)
        var picked: JalaliDate? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Soh3ilTheme {
                    MonthGridView(first.year, first.month, first, first, emptyList(), listOf(holiday)) { picked = it }
                }
            }
        }
        compose.onNodeWithContentDescription("جمعه، تعطیل رسمی", substring = true)
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("۳۱ ${first.monthNameFa}", substring = true)
            .performScrollTo().performClick()
        compose.runOnIdle { Assert.assertEquals(31, picked?.day) }
    }
}
