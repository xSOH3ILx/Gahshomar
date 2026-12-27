package com.soh3il.calendar

import android.app.job.*
import android.content.ComponentName
import android.content.Context
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.scheduler.IcsHelper
import kotlinx.coroutines.*

class BackupJob : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = CoroutineScope(Dispatchers.IO).launch {
            try {
                backup(applicationContext)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                android.util.Log.w("BackupJob", "Backup unavailable")
            } finally {
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }

    companion object {
        private const val ID = 3170
        fun reconcile(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (!UserPreferences.isAutoBackupEnabled(context)) {
                scheduler.cancel(ID)
            } else if (scheduler.getPendingJob(ID) == null) {
                scheduler.schedule(JobInfo.Builder(ID, ComponentName(context, BackupJob::class.java))
                    .setPeriodic(6 * 60 * 60 * 1000L)
                    .setPersisted(true)
                    .build())
            }
        }

        suspend fun backup(context: Context) {
            if (!IcsHelper.backupDue(context)) return
            val all = Soh3ilDatabase.getInstance(context).reminderDao().getAllRemindersSync()
            IcsHelper.runAutoBackupIfNeeded(context, all.map { it.toDomain() })
        }
    }
}
