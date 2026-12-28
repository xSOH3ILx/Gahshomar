package com.soh3il.calendar

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.theme.FarsiHolidayRed
import com.soh3il.core.designsystem.theme.Soh3ilTheme
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.AppTheme
import com.soh3il.feature.calendar.components.DayCell
import com.soh3il.feature.calendar.components.MonthGridView
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"],
    qualifiers = "w320dp-h640dp-mdpi")
class MonthAppearanceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lightDayStyles() = checkDays(AppTheme.LIGHT)
    @Test fun darkDayStyles() = checkDays(AppTheme.DARK)

    private fun checkDays(theme: AppTheme) {
        lateinit var colors: ColorScheme
        compose.setContent {
            Soh3ilTheme(themePreference = theme, dynamicColor = false) {
                colors = MaterialTheme.colorScheme
                Surface {
                    Row {
                        for (day in 1..5) {
                            Box(Modifier.width(56.dp)) {
                                DayCell(
                                    dayNumber = day, isSelected = day == 3 || day == 4, isToday = day == 2,
                                    isHoliday = day >= 4, hasReminder = day == 4,
                                    eventsCount = if (day == 4) 2 else 0, monthName = "مهر",
                                    cellHeight = 56.dp, onClick = {}
                                )
                            }
                        }
                    }
                }
            }
        }
        fun pixels(label: String) = compose.onNodeWithContentDescription(label).captureToImage().toPixelMap()
        // At mdpi the shape begins 3 pixels inside its 56 dp touch target.
        val ordinary = pixels("۱ مهر")
        for (x in 0..8) assertEquals(colors.surface.toArgb(), ordinary[x, 28].toArgb())
        assertEquals(colors.primary.toArgb(), pixels("۲ مهر، امروز")[3, 28].toArgb())
        assertEquals(colors.secondaryContainer.toArgb(), pixels("۳ مهر")[8, 28].toArgb())
        val holiday = pixels("۴ مهر، تعطیل رسمی، دارای ۲ یادآور")
        assertEquals(FarsiHolidayRed.toArgb(), holiday[8, 28].toArgb())
        assertEquals(android.graphics.Color.WHITE, holiday[28, 48].toArgb())
        assertEquals(colors.errorContainer.toArgb(), pixels("۵ مهر، تعطیل رسمی")[8, 28].toArgb())
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun sixWeeksFitWithoutScrollingWhenOnlyTheLastFewPixelsAreMissing() {
        val first = JalaliDate(1405, 8, 1)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Soh3ilTheme {
                    Box(Modifier.height(455.dp)) {
                        MonthGridView(first.year, first.month, first, first, emptyList(), emptyList()) {}
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("۱ آبان، امروز", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("۳۰ آبان").assertIsDisplayed()
    }

    @Test fun compactSixWeekMonthBringsTheSelectedDayIntoView() {
        val first = (1..6).map { JalaliDate(1405, it, 1) }.first { it.dayOfWeek >= 6 }
        val last = first.plusDays(30)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Soh3ilTheme {
                    Box(Modifier.height(340.dp)) {
                        MonthGridView(first.year, first.month, last, first, emptyList(), emptyList()) {}
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("۳۱ ${first.monthNameFa}", substring = true)
            .assertIsSelected().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }
}
