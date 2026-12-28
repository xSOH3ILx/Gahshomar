package com.soh3il.calendar.state

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.soh3il.calendar.MainActivity
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import org.junit.Rule
import org.junit.Test

class HostStateRestorationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun displayedMonthSurvivesActivityRecreation() {
        val date = JalaliDate.now().plusMonths(1)
        val title = "${date.monthNameFa} ${date.year.toPersianDigits()}"
        compose.onNodeWithText("ماهانه").performClick()
        compose.onNodeWithContentDescription("ماه بعد").performClick()
        compose.onNodeWithText(title).assertExists()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(title).assertExists()
    }

    @Test fun dailyEventSurvivesActivityRecreation() {
        compose.onNodeWithText("روزانه").performClick()
        compose.onNodeWithContentDescription("روز بعد").performClick()
        compose.onNodeWithContentDescription("افزودن رویداد ساعت ۱۰:۰۰").performClick()
        compose.onNodeWithText("عنوان یادآور").performTextInput("قرار فردا")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("عنوان یادآور").assertTextContains("قرار فردا")
        compose.onNodeWithText("ساعت ۱۰:۰۰").assertExists()
    }

    @Test fun openReminderAndDraftSurviveActivityRecreation() {
        compose.onNodeWithText("ماهانه").performClick()
        compose.onNodeWithContentDescription("افزودن یادآور").performClick()
        compose.onNodeWithText("عنوان یادآور").performTextInput("آزمون بازسازی صفحه")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("عنوان یادآور").assertTextContains("آزمون بازسازی صفحه")
    }
}
