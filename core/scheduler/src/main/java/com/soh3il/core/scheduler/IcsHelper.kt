package com.soh3il.core.scheduler

import com.soh3il.core.jalali.IcsExporter
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.soh3il.core.jalali.IcsParser
import com.soh3il.core.model.Reminder
import com.soh3il.core.database.preferences.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

object IcsHelper {

    private const val MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024L // 10 MB

    fun exportToIcsString(reminders: List<Reminder>): String =
        IcsExporter.exportToIcsString(reminders)

    fun importFromIcsStream(inputStream: InputStream): List<Reminder> =
        IcsParser.importFromIcsStream(inputStream, strict = true)

    suspend fun importFromIcsUri(context: Context, uri: Uri): List<Reminder> = withContext(Dispatchers.IO) {
        val contentResolver = context.contentResolver
        val size = runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: -1L

        if (size > MAX_FILE_SIZE_BYTES) {
            throw IllegalArgumentException("حجم فایل تقویم فراتر از سقف مجاز (۱۰ مگابایت) است")
        }

        contentResolver.openInputStream(uri)?.use { stream ->
            importFromIcsStream(stream)
        } ?: throw java.io.IOException("فایل تقویم باز نشد")
    }

    fun shareIcsFile(context: Context, reminders: List<Reminder>) {
        val icsData = exportToIcsString(reminders)
        val exportDir = File(context.cacheDir, "calendar_exports").apply { if (!exists()) mkdirs() }
        val file = File(exportDir, "SOH3IL_Calendar_Export.ics")
        file.writeText(icsData, Charsets.UTF_8)

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "اشتراک فایل تقویم"))
    }

    fun runAutoBackupIfNeeded(context: Context, reminders: List<Reminder>) {
        if (!UserPreferences.isAutoBackupEnabled(context)) return
        val last = UserPreferences.getAutoBackupLastAt(context)
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        if (last != 0L && now - last < dayMs) return
        try {
            val icsData = exportToIcsString(reminders)
            val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
            val backupDir = File(baseDir, "backups").apply { if (!exists()) mkdirs() }
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date(now))
            File(backupDir, "SOH3IL_backup_$stamp.ics").writeText(icsData, Charsets.UTF_8)
            backupDir.listFiles()?.sortedByDescending { it.name }?.drop(7)?.forEach { it.delete() }
            UserPreferences.setAutoBackupLastAt(context, now)
        } catch (e: Exception) {
            android.util.Log.w("IcsHelper", "auto backup failed", e)
        }
    }
}
