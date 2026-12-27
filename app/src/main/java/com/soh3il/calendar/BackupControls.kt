package com.soh3il.calendar

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.scheduler.IcsHelper
import java.io.File
import kotlinx.coroutines.*

private fun label(files: List<File>): String {
    val time = files.first().lastModified()
    val date = JalaliDate.fromEpochMillis(time)
    val clock = java.time.Instant.ofEpochMilli(time).atZone(com.soh3il.core.jalali.CalendarTimeZone.current)
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    return "${date.day} ${date.monthNameFa} ${date.year}، ساعت $clock".toPersianDigits()
}

@Composable
internal fun BackupControls(context: Context, db: Soh3ilDatabase) {
    var versions by remember { mutableStateOf<List<List<File>>>(emptyList()) }
    var selected by remember { mutableStateOf<List<File>?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(context) {
        while (isActive) {
            versions = withContext(Dispatchers.IO) { IcsHelper.backups(context) }
            delay(10_000)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        val latest = versions.firstOrNull()
        Text(if (latest == null) "هنوز نسخه‌ای ذخیره نشده است." else "آخرین پشتیبان موفق، ${label(latest)}",
            style = MaterialTheme.typography.bodyMedium)
        if (latest != null) OutlinedButton(onClick = { expanded = true }, enabled = !busy) {
            Text("بازیابی پشتیبان")
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (expanded) AlertDialog(
        onDismissRequest = { expanded = false },
        title = { Text("انتخاب نسخه") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                versions.forEach { files ->
                    TextButton(onClick = { selected = files; expanded = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(label(files))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { expanded = false }) { Text("بستن") } }
    )
    selected?.let { files ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("بازیابی یادآورها") },
            text = { Text("نسخهٔ ${label(files)} به یادآورهای فعلی اضافه می‌شود. موارد یکسان نادیده گرفته می‌شوند. یادآورهای حذف‌شده ممکن است دوباره فعال شوند.") },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("انصراف") } },
            confirmButton = {
                TextButton(onClick = {
                    selected = null
                    busy = true
                    scope.launch {
                        try {
                            val added = withContext(Dispatchers.IO) {
                                check(files in IcsHelper.backups(context))
                                val rows = files.flatMap { it.inputStream().use(IcsHelper::importFromIcsStream) }
                                ReminderMutations.importReminders(context, db, rows).getOrThrow().second
                            }
                            Toast.makeText(context, "${added.toPersianDigits()} یادآور اضافه شد", Toast.LENGTH_LONG).show()
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            Toast.makeText(context, "بازیابی کامل نشد. یادآورها را بررسی کنید.", Toast.LENGTH_LONG).show()
                        } finally { busy = false }
                    }
                }) { Text("بازیابی") }
            }
        )
    }
}
