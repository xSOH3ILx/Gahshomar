package com.soh3il.calendar

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.theme.Soh3ilTheme
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Reminder
import com.soh3il.feature.reminder.AddReminderSheet
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"],
    qualifiers = "w360dp-h640dp-mdpi")
class EventFormLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun saveStaysInPlaceAndRevealsMissingTitleAtLargeFontSize() {
        RuntimeEnvironment.setFontScale(1.5f)
        var saved: Reminder? = null
        compose.setContent {
            Soh3ilTheme {
                AddReminderSheet(
                    initialDate = JalaliDate(1450, 1, 1), initialHour = 10,
                    onDismiss = {}, onSaveReminder = { saved = it }
                )
            }
        }
        val save = compose.onNodeWithText("ثبت و زمان‌بندی یادآور")
        val title = compose.onNodeWithText("عنوان یادآور")
        val before = save.assertIsDisplayed().assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        compose.onNodeWithText("جزئیات بیشتر").performScrollTo().performClick()
        val last = compose.onNodeWithText("شمارش معکوس تا رویداد")
        last.performScrollTo().assertIsDisplayed()
        title.assertIsNotDisplayed()
        assertTrue(last.getUnclippedBoundsInRoot().bottom <= before.top)
        assertEquals(before, save.assertIsDisplayed().getUnclippedBoundsInRoot())
        save.performClick()
        compose.onNodeWithText("لطفاً عنوان یادآور را وارد کنید").assertIsDisplayed()
        title.assertIsFocused().performTextInput("جلسه")
        last.performScrollTo()
        save.assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("جلسه", saved?.title) }
    }
}
