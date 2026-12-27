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

    suspend fun shareIcsFile(context: Context, reminders: List<Reminder>) {
        val uris = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "calendar_exports").apply { mkdirs() }
            dir.listFiles().orEmpty().filter {
                it.name.startsWith("Gahshomar_") && it.extension == "ics" &&
                    System.currentTimeMillis() - it.lastModified() > 86_400_000L
            }.forEach { it.delete() }
            val files = writeParts(dir, "Gahshomar_${System.currentTimeMillis()}", reminders)
            ArrayList(files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) })
        }
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
            else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        intent.type = "text/calendar"
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "اشتراک فایل تقویم"))
    }

    private fun writeParts(dir: File, prefix: String, reminders: List<Reminder>): List<File> {
        val files = mutableListOf<File>()
        try {
            IcsExporter.exportParts(reminders).forEachIndexed { index, text ->
                val file = File(dir, "${prefix}_part${index + 1}.ics")
                files.add(file)
                file.writeText(text)
            }
            return files
        } catch (error: Exception) {
            files.forEach { it.delete() }
            throw error
        }
    }

    fun backupDue(context: Context): Boolean {
        val last = UserPreferences.getAutoBackupLastAt(context)
        return UserPreferences.isAutoBackupEnabled(context) &&
            (last == 0L || System.currentTimeMillis() - last >= 86_400_000L)
    }

    private fun directory(context: Context) = File(context.getExternalFilesDir(null) ?: context.filesDir, "backups")

    @Synchronized
    fun backups(context: Context): List<List<File>> =
        directory(context).listFiles().orEmpty().filter {
            it.isFile && it.name.startsWith("SOH3IL_backup_") && it.extension == "ics"
        }.groupBy { it.nameWithoutExtension.substringBefore("_part") }
            .toSortedMap(reverseOrder()).values.mapNotNull { group ->
                val ordered = group.sortedBy { it.nameWithoutExtension.substringAfter("_part").substringBefore("_of").toIntOrNull() }
                val expected = ordered.first().nameWithoutExtension.substringAfterLast("_of", "1").toIntOrNull()
                ordered.takeIf { it.size == expected }
            }

    @Synchronized
    fun runAutoBackupIfNeeded(context: Context, reminders: List<Reminder>) {
        if (!backupDue(context)) return
        val now = System.currentTimeMillis()
        val dir = directory(context).apply { mkdirs() }
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date(now))
        val staging = File(dir, ".pending").apply { mkdirs() }
        val parts = writeParts(staging, "SOH3IL_backup_$stamp", reminders)
        val moved = mutableListOf<File>()
        try {
            parts.forEach { part ->
                val target = File(dir, "${part.nameWithoutExtension}_of${parts.size}.ics")
                check(part.renameTo(target))
                moved.add(target)
            }
        } catch (error: Exception) {
            moved.forEach { it.delete() }
            throw error
        }
        UserPreferences.setAutoBackupLastAt(context, now)
        backups(context).drop(7).flatten().forEach { it.delete() }
    }
}
