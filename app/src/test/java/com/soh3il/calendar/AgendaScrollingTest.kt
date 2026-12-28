package com.soh3il.calendar

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.theme.Soh3ilTheme
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Reminder
import com.soh3il.feature.calendar.AgendaView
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
    qualifiers = "w360dp-h640dp-mdpi")
class AgendaScrollingTest {
    @get:Rule val compose = createComposeRule()

    private val first = JalaliDate(1405, 6, 31)
    private val second = first.plusDays(1)
    private val events = listOf(first, second).flatMap { day ->
        List(16) { i ->
            Reminder(
                id = day.toJdn() * 100 + i, title = "جلسه ${i.toPersianDigits()}",
                jalaliYear = day.year, jalaliMonth = day.month, jalaliDay = day.day,
                hour = i, minute = 15, colorHex = "#2563EB"
            )
        }
    }

    private fun label(day: JalaliDate) =
        "${day.dayOfWeekNameFa}، ${day.day.toPersianDigits()} ${day.monthNameFa}"

    private fun waitForDay(day: JalaliDate) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(label(day)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun assertPinned(day: JalaliDate) {
        val top = compose.onNodeWithTag("agenda-list").getUnclippedBoundsInRoot().top
        val header = compose.onNodeWithText(label(day)).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Header $header, viewport top $top", header.top in top..(top + 8.dp))
    }

    @Test fun scrollingCollapsesFiltersAndReversingRestoresThemWithoutLosingTheDay() {
        compose.setContent {
            Soh3ilTheme { AgendaView(first, events, onReminderClick = {}) }
        }
        waitForDay(first)
        val list = compose.onNodeWithTag("agenda-list")
        val initialTop = list.getUnclippedBoundsInRoot().top
        list.performTouchInput { swipe(center, center - Offset(0f, 160f), 500) }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        assertTrue(list.getUnclippedBoundsInRoot().top < initialTop)
        assertPinned(first)
        list.performTouchInput { swipe(center, center + Offset(0f, 95f), 500) }
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        assertPinned(first)
    }

    @Test fun filteredPinnedHeaderChangesMonthAndAddsToTheVisibleDay() {
        var addDate: JalaliDate? = null
        var opened: JalaliDate? = null
        compose.setContent {
            Soh3ilTheme {
                AgendaView(first, events, onReminderClick = {}, onAdd = { addDate = it }, onOpenDate = { opened = it })
            }
        }
        waitForDay(first)
        compose.onNodeWithText("کاری").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("جلسه")
        waitForDay(first)
        val list = compose.onNodeWithTag("agenda-list")
        list.performTouchInput { swipe(center, center - Offset(0f, 150f), 500) }
        compose.onNodeWithContentDescription("نمایش جستجو و فیلترها").assertIsDisplayed()
        compose.onNodeWithText("۲").assertIsDisplayed()
        assertPinned(first)
        list.performScrollToIndex(2)
        list.performTouchInput { swipe(center, center - Offset(0f, 120f), 500) }
        assertPinned(second)
        compose.onNodeWithText("مهر ۱۴۰۵").assertIsDisplayed()
        compose.onNodeWithText("افزودن رویداد").performClick()
        compose.onNodeWithText(label(second)).performClick()
        compose.runOnIdle {
            assertEquals(second, addDate)
            assertEquals(second, opened)
        }
        compose.onNodeWithContentDescription("نمایش جستجو و فیلترها").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("جلسه")
        compose.onNodeWithText("کاری").assertIsSelected()
        assertPinned(second)
    }
}
