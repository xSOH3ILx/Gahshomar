package com.soh3il.calendar

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.theme.Soh3ilTheme
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Occasion
import com.soh3il.feature.calendar.BirthDateDialog
import com.soh3il.feature.calendar.components.MonthGridView
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"])
class CalendarControlsTest {
    @get:Rule val compose = createComposeRule()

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
