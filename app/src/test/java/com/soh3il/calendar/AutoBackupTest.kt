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

    @Test fun backupIncludesDisabledAndCountdownRecords() = kotlinx.coroutines.runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = com.soh3il.core.database.Soh3ilDatabase.getInstance(context)
        val r = Reminder(title = "test", jalaliYear = 1404, jalaliMonth = 1, jalaliDay = 15,
            hour = 9, minute = 0, isEnabled = false, showCountdown = true)
        db.reminderDao().insertReminder(com.soh3il.core.database.entity.ReminderEntity.fromDomain(r))
        UserPreferences.setAutoBackupEnabled(context, true)
        UserPreferences.setAutoBackupLastAt(context, 0)
        BackupJob.backup(context)
        val files = IcsHelper.backups(context).first()
        val rows = files.flatMap { it.inputStream().use(IcsHelper::importFromIcsStream) }
        assertTrue(r in rows)
    }

    @Test fun jobTracksPreferenceAndSurvivesReboot() {
        val context = RuntimeEnvironment.getApplication()
        val jobs = requireNotNull(context.getSystemService(android.app.job.JobScheduler::class.java))
        UserPreferences.setAutoBackupEnabled(context, true)
        BackupJob.reconcile(context)
        BackupJob.reconcile(context)
        val job = jobs.allPendingJobs.single { it.service.className == BackupJob::class.java.name }
        assertTrue(job.isPeriodic && job.isPersisted)
        UserPreferences.setAutoBackupEnabled(context, false)
        BackupJob.reconcile(context)
        assertTrue(jobs.getPendingJob(job.id) == null)
    }

}
