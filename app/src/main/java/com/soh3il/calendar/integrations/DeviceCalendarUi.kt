package com.soh3il.calendar.integrations

import android.Manifest
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import com.soh3il.calendar.widget.CalendarAppWidgetProvider
import com.soh3il.core.designsystem.components.FarsiSwitchRow
import com.soh3il.core.jalali.JalaliDate
import com.soh3il.core.model.Reminder
import kotlinx.coroutines.*

@Composable
internal fun DeviceCalendarSettings(context: Context) {
    val prefs = DeviceEvents.prefs(context)
    var selected by remember { mutableStateOf(DeviceEvents.ids(context)) }
    var defaultDevice by remember { mutableStateOf(prefs.getBoolean("defaultDevice", false)) }
    var show by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) show = true else Toast.makeText(context,
            "بدون مجوز، فقط رویدادهای محلی نمایش داده می‌شوند", Toast.LENGTH_LONG).show()
    }
    Column {
        FarsiSwitchRow(title = "ثبت پیش‌فرض در تقویم گوشی", checked = defaultDevice,
            subtitle = "برای رویداد جدید، فرم تقویم گوشی باز می‌شود. حساب و اعلان را همان‌جا انتخاب کنید.",
            onCheckedChange = { defaultDevice = it; prefs.edit { putBoolean("defaultDevice", it) } })
        TextButton(onClick = {
            if (DeviceEvents.allowed(context)) show = true else permission.launch(Manifest.permission.READ_CALENDAR)
        }) { Text("انتخاب تقویم‌های گوشی برای نمایش") }
        if (selected.isNotEmpty()) TextButton(onClick = {
            selected = emptySet()
            prefs.edit { remove("visible") }
            CalendarAppWidgetProvider.requestUpdate(context)
        }) { Text("توقف نمایش رویدادهای گوشی") }
        if (show) {
            val calendars by produceState<Map<String,String>?>(null) {
                value = withContext(Dispatchers.IO) {
                    try { DeviceEvents.calendars(context) } catch (_: RuntimeException) { emptyMap() }
                }
            }
            var draft by remember { mutableStateOf(selected) }
            AlertDialog(onDismissRequest = { show = false }, title = { Text("تقویم‌های قابل نمایش") },
                text = {
                    androidx.compose.foundation.lazy.LazyColumn {
                        if (calendars.isNullOrEmpty()) item {
                            Text(if (calendars == null) "در حال خواندن…" else "تقویمی در دسترس نیست")
                        }
                        calendars.orEmpty().forEach { (id,name) ->
                            item(key = id) { FarsiSwitchRow(title = name, checked = id in draft,
                                onCheckedChange = { draft = if (it) draft + id else draft - id }) }
                        }
                    }
                }, confirmButton = {
                    TextButton(enabled = calendars != null, onClick = {
                        selected = draft.intersect(calendars.orEmpty().keys)
                        prefs.edit { putStringSet("visible", selected) }
                        CalendarAppWidgetProvider.requestUpdate(context)
                        show = false
                    }) { Text("اعمال") }
                }, dismissButton = { TextButton(onClick = { show = false }) { Text("انصراف") } })
        }
    }
}

@Composable
internal fun deviceRows(center: JalaliDate, search: Boolean, revision: Int, local: List<Reminder>): List<Reminder> {
    val context = LocalContext.current
    val enabled = DeviceEvents.allowed(context) && DeviceEvents.ids(context).isNotEmpty()
    if (!enabled) return emptyList()
    var changes by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { changes++ }
        }
        val resolver = context.contentResolver
        try { resolver.registerContentObserver(CalendarContract.Events.CONTENT_URI, true, observer) }
        catch (_: SecurityException) { /* Refreshed again on resume. */ }
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    val rows by produceState(emptyList<Reminder>(), center, search, revision, local, changes) {
        value = withContext(Dispatchers.IO) {
            try {
                DeviceEvents.read(context, center.plusDays(if (search) -365 else -62),
                    if (search) 1096 else 125, local.mapTo(hashSetOf()) { it.id })
            } catch (_: RuntimeException) { emptyList() }
        }
    }
    return rows
}
