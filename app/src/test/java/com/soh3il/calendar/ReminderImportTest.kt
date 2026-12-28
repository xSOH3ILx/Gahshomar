package com.soh3il.calendar

import android.app.Application
import android.net.Uri
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.jalali.IcsExporter
import com.soh3il.core.jalali.IcsParser
import com.soh3il.core.model.Reminder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, instrumentedPackages = ["com.soh3il"])
class ReminderImportTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val db get() = Soh3ilDatabase.getInstance(context)
    @Before fun clearReminders() = runBlocking {
        db.reminderDao().getAllRemindersSync().forEach { db.reminderDao().deleteReminderById(it.id) }
    }
    private fun reminder() = Reminder(title = "fixture", jalaliYear = 1406, jalaliMonth = 1,
        jalaliDay = 1, hour = 9, minute = 0)
    private suspend fun import(items: List<Reminder>): Pair<Int, Int> {
        UserPreferences.setPersistentNotificationEnabled(context, false)
        val uri = Uri.parse("content://audit/events")
        shadowOf(context.contentResolver).registerInputStream(uri,
            ByteArrayInputStream(IcsExporter.exportToIcsString(items).toByteArray()))
        return ReminderMutations.importIcs(context, db, uri).getOrThrow()
    }
    @Test fun duplicatesInsideOneFileAreInsertedOnlyOnce() = runBlocking {
        assertEquals(2 to 1, import(listOf(reminder(), reminder())))
        assertEquals(1, db.reminderDao().getAllRemindersSync().size)
        assertEquals(2 to 0, import(listOf(reminder(), reminder())))
    }
    @Test fun differentDescriptionsAtTheSameDateAndTitleAreNotDiscarded() = runBlocking {
        assertEquals(1 to 1, import(listOf(reminder())))
        assertEquals(1 to 1, import(listOf(reminder().copy(description = "distinct"))))
        assertEquals(2, db.reminderDao().getAllRemindersSync().size)
    }
    @Test fun databaseFailureRollsBackTheEntireImportBatch() = runBlocking {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TRIGGER fail_import BEFORE INSERT ON reminders WHEN NEW.title = 'reject' BEGIN SELECT RAISE(ABORT, 'test failure'); END")
        try {
            try {
                import(listOf(reminder().copy(title = "first"), reminder().copy(title = "reject")))
                fail("Expected an insert failure")
            } catch (expected: Exception) {
                assertTrue(db.reminderDao().getAllRemindersSync().isEmpty())
            }
        } finally {
            sql.execSQL("DROP TRIGGER IF EXISTS fail_import")
        }
    }

    @Test fun togglingCountdownPersistsAndMigrationAddsDefaultZero(): Unit = runBlocking {
        UserPreferences.setPersistentNotificationEnabled(context, false)
        val id = db.reminderDao().insertReminder(com.soh3il.core.database.entity.ReminderEntity.fromDomain(reminder()))
        assertFalse(db.reminderDao().getReminderById(id)!!.showCountdown)

        ReminderMutations.setCountdown(context, db, id, true)
        assertTrue(db.reminderDao().getReminderById(id)!!.showCountdown)

        val dbName = "migration_test_${System.nanoTime()}.db"
        val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val v1Helper = factory.create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, " +
                                "description TEXT NOT NULL, jalaliYear INTEGER NOT NULL, jalaliMonth INTEGER NOT NULL, " +
                                "jalaliDay INTEGER NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, " +
                                "recurrenceRule TEXT NOT NULL, preReminders TEXT NOT NULL, isEnabled INTEGER NOT NULL, " +
                                "colorHex TEXT NOT NULL, nextTriggerEpochMillis INTEGER NOT NULL)"
                        )
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v1Helper.writableDatabase.use { v1Db ->
            v1Db.execSQL(
                "INSERT INTO reminders (title, description, jalaliYear, jalaliMonth, jalaliDay, hour, minute, recurrenceRule, preReminders, isEnabled, colorHex, nextTriggerEpochMillis) " +
                    "VALUES ('legacy', '', 1406, 1, 1, 9, 0, 'NONE|1|||SNAP_TO_LAST_DAY', '', 1, '#2563EB', 0)"
            )
            Soh3ilDatabase.MIGRATION_1_2.migrate(v1Db)
            Soh3ilDatabase.MIGRATION_2_3.migrate(v1Db)
            v1Db.query("SELECT title, showCountdown, durationMinutes, allDay, location FROM reminders WHERE title = 'legacy'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy", cursor.getString(0))
                assertEquals(0, cursor.getInt(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals("", cursor.getString(4))
            }
        }
        context.deleteDatabase(dbName)
    }


    @Test fun eventDurationsAndLocationSurviveRoomAndIcs() = runBlocking {
        val records = listOf(45, 120).map { reminder().copy(durationMinutes = it, location = "اتاق دوم") }
        assertEquals(2 to 2, import(records))
        assertEquals(listOf(45, 120), db.reminderDao().getAllRemindersSync().map { it.toDomain().durationMinutes }.sorted())
        assertTrue(db.reminderDao().getAllRemindersSync().all { it.location == "اتاق دوم" })
    }

    @Test fun countdownRoundTripAndLegacyDuplicates() = runBlocking {
        val r = reminder().copy(showCountdown = true)
        assertEquals(1 to 1, import(listOf(r)))
        assertTrue(db.reminderDao().getAllRemindersSync().single().showCountdown)
        assertEquals(1 to 0, import(listOf(r)))
        assertEquals(1 to 0, import(listOf(reminder())))
    }

    @Test fun birthdayYearsCoverNowruzAndDisplayedYear() {
        val years = com.soh3il.calendar.integrations.agendaYears(com.soh3il.core.jalali.JalaliDate(1405,12,28),1390)
        assertTrue(years.containsAll(listOf(1390,1404,1405,1406,1407)))
    }


    @Test fun changingAndRemovingSilentEventsRequestsWidgetRefresh() = runBlocking {
        UserPreferences.setPersistentNotificationEnabled(context, false)
        val app = shadowOf(context)
        fun refreshCount() = app.broadcastIntents.count {
            it.action == com.soh3il.calendar.widget.WidgetUpdates.ACTION_REFRESH
        }
        val count = refreshCount()
        ReminderMutations.save(context, db, reminder().copy(durationMinutes = 75, isEnabled = false))
        val data = db.reminderDao().getAllRemindersSync().single().toDomain()
        assertTrue(refreshCount() > count)
        val saved = refreshCount()
        ReminderMutations.save(context, db, data.copy(title = "ویرایش"))
        assertTrue(refreshCount() > saved)
        val edited = refreshCount()
        ReminderMutations.delete(context, db, data)
        assertTrue(refreshCount() > edited)
    }
}
