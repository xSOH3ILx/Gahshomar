package com.soh3il.calendar

import android.app.Application
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.model.Reminder
import com.soh3il.core.scheduler.IcsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AutoBackupTest {

    @Test
    fun dailyBackupRunsAtMostOnceInTwentyFourHours() {
        val context = RuntimeEnvironment.getApplication()
        val backupDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "backups")
        backupDir.deleteRecursively()

        UserPreferences.setAutoBackupEnabled(context, true)
        UserPreferences.setAutoBackupLastAt(context, 0L)
        val reminders = listOf(
            Reminder(
                id = 1,
                title = "پشتیبان",
                jalaliYear = 1404,
                jalaliMonth = 1,
                jalaliDay = 1,
                hour = 9,
                minute = 0
            )
        )

        IcsHelper.runAutoBackupIfNeeded(context, reminders)
        val first = backupDir.listFiles().orEmpty().filter { it.extension == "ics" }
        assertEquals(1, first.size)
        assertTrue(first.single().readText().contains("BEGIN:VCALENDAR"))

        IcsHelper.runAutoBackupIfNeeded(context, reminders)
        assertEquals(1, backupDir.listFiles().orEmpty().count { it.extension == "ics" })
    }
}
