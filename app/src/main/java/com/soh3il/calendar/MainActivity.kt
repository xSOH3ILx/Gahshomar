package com.soh3il.calendar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.soh3il.calendar.integrations.rememberCalendarSyncAction
import com.soh3il.calendar.integrations.rememberContactBirthdays
import com.soh3il.core.database.Soh3ilDatabase
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.designsystem.theme.Soh3ilTheme
import com.soh3il.feature.calendar.CalendarScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var deviceRevision by androidx.compose.runtime.mutableIntStateOf(0)

    private var widgetDestination by mutableStateOf<com.soh3il.calendar.widget.WidgetDestination?>(null)
    private var notificationReminderId by mutableStateOf<Long?>(null)

    private var integrationRefreshVersion by mutableStateOf(0)
    private var calendarSyncAfterGrant by mutableStateOf(false)

    private val requestContactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                UserPreferences.setContactBirthdaysEnabled(this, true)
                integrationRefreshVersion++
            }
        }

    private val requestCalendarPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants[Manifest.permission.READ_CALENDAR] == true &&
                grants[Manifest.permission.WRITE_CALENDAR] == true
            if (granted) calendarSyncAfterGrant = true
            integrationRefreshVersion++
        }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                android.widget.Toast.makeText(
                    this,
                    "بدون مجوز اعلان، یادآورها نمایش داده نمی‌شوند و انجام‌شده حساب نمی‌شوند.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            } else {
                recoverMissedAlarms()
                if (UserPreferences.isPersistentNotificationEnabled(this)) {
                    com.soh3il.core.scheduler.PersistentNotificationHelper.updateNotification(this)
                }
            }
        }

    private var openAddReminderTrigger by mutableStateOf(false)
    private var openConverterTrigger by mutableStateOf(false)
    private var openTodayTrigger by mutableStateOf(false)

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        com.soh3il.calendar.widget.WidgetNavigation.parse(intent)?.let { widgetDestination = it }
        notificationReminderId = intent.getLongExtra(com.soh3il.core.scheduler.NotificationHelper.EXTRA_REMINDER_ID, 0L).takeIf { it > 0 }
        if (notificationReminderId != null) widgetDestination = null
        if (
            intent.action == com.soh3il.core.scheduler.PersistentNotificationHelper.ACTION_OPEN_ADD_REMINDER ||
            intent.getBooleanExtra(com.soh3il.core.scheduler.PersistentNotificationHelper.EXTRA_OPEN_ADD_REMINDER, false)
        ) {
            openAddReminderTrigger = true
        }
        when (intent.getStringExtra("extra_action")) {
            "ADD_REMINDER" -> openAddReminderTrigger = true
            "OPEN_TODAY" -> openTodayTrigger = true
            "OPEN_CONVERTER" -> openConverterTrigger = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val db = Soh3ilDatabase.getInstance(this)
        if (savedInstanceState == null) handleIncomingIntent(intent)
        else {
            @Suppress("DEPRECATION")
            val pending = savedInstanceState.getParcelable<Intent>("pending_widget_navigation")
            widgetDestination = com.soh3il.calendar.widget.WidgetNavigation.parse(pending)
            notificationReminderId = savedInstanceState.getLong("pending_notification_reminder", 0L).takeIf { it > 0 }
            openConverterTrigger = savedInstanceState.getBoolean("pending_converter")
        }

        setContent {
            val context = LocalContext.current
            var currentTheme by remember { mutableStateOf(UserPreferences.getTheme(context)) }
            var isAmoled by remember { mutableStateOf(UserPreferences.isAmoled(context)) }

            Soh3ilTheme(themePreference = currentTheme, isAmoled = isAmoled) {
                val coroutineScope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }
                var currentTab by rememberSaveable { mutableStateOf(0) } // 0=Calendar, 1=Settings
                var editor by rememberSaveable { mutableStateOf<EditorTarget?>(null) }
                val syncCalendar = rememberCalendarSyncAction(
                    context = context,
                    db = db,
                    autoStart = calendarSyncAfterGrant,
                    onAutoStartConsumed = { calendarSyncAfterGrant = false }
                ) {
                    requestCalendarPermissions.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                }
                var showWidgetPicker by rememberSaveable { mutableStateOf(false) }
                var navigationDateJdn by rememberSaveable { mutableStateOf<Long?>(null) }
                var reminderSession by rememberSaveable { mutableStateOf(0) }
                val tabState = rememberSaveableStateHolder()

                val remindersState by db.reminderDao().getAllReminders().collectAsState(initial = null)
                val reminders = remember(remindersState) { remindersState.orEmpty().map { it.toDomain() } }
                val editingReminder = reminders.firstOrNull { it.id == editor?.id }
                ResolveReminderEntry(notificationReminderId, reminders.takeIf { remindersState != null }) {
                    widgetDestination = it
                    notificationReminderId = null
                }
                com.soh3il.calendar.widget.WidgetNavigationPrompt(
                    destination = widgetDestination, hasDraft = editor != null,
                    ready = widgetEntryReady(widgetDestination, reminders, db),
                    onCancel = { widgetDestination = null },
                    onProceed = { destination ->
                        reminderSession++
                        currentTab = 0
                        val target = reminders.firstOrNull { it.id == destination.reminderId }
                        editor = when {
                            destination.add -> EditorTarget.quick()
                            target != null -> EditorTarget(destination.date.toJdn(), id = target.id)
                            else -> null
                        }
                        navigationDateJdn = editor?.date ?: destination.date.toJdn()
                        destination.device?.let { coroutineScope.launch { openWidgetDevice(context, destination.date, it) } }
                        if (destination.reminderId != null && target == null) {
                            android.widget.Toast.makeText(context, "این یادآور دیگر در برنامه نیست", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        widgetDestination = null
                    }
                )
                var birthdaySolarYear by rememberSaveable { mutableStateOf(com.soh3il.core.jalali.JalaliDate.now().year) }
                val contactsPermissionGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CONTACTS
                ) == PackageManager.PERMISSION_GRANTED
                val contactBirthdaysEnabled = UserPreferences.isContactBirthdaysEnabled(context)
                val contactBirthdays = rememberContactBirthdays(
                    context, birthdaySolarYear, contactBirthdaysEnabled,
                    contactsPermissionGranted, integrationRefreshVersion
                )
                var birthJdn by rememberSaveable { mutableStateOf(UserPreferences.getBirthJdn(context)) }
                var showBirthDatePicker by rememberSaveable { mutableStateOf(false) }
                if (showBirthDatePicker) {
                    com.soh3il.feature.calendar.BirthDateDialog(birthJdn, { showBirthDatePicker = false }) {
                        birthJdn = it
                        UserPreferences.setBirthJdn(context, it)
                        showBirthDatePicker = false
                    }
                }

                val currentVersion = remember { installedVersion(context) }

                // Update persistent notification, Home Screen Widget, and Live Launcher Icon
                androidx.compose.runtime.LaunchedEffect(remindersState) {
                    withContext(Dispatchers.IO) {
                        if (remindersState == null) com.soh3il.core.scheduler.PersistentNotificationHelper.updateNotification(context)
                        else com.soh3il.core.scheduler.PersistentNotificationHelper.updateNotification(context, reminders)
                        com.soh3il.core.scheduler.LiveIconHelper.updateLiveIcon(context)
                        com.soh3il.core.scheduler.MidnightScheduler.scheduleMidnightAlarm(context)
                    }
                }

                // Check if opened from notification or app shortcut
                androidx.compose.runtime.LaunchedEffect(openAddReminderTrigger, openTodayTrigger, openConverterTrigger) {
                    if (openAddReminderTrigger) {
                        currentTab = 0
                        reminderSession++
                        editor = EditorTarget(com.soh3il.core.jalali.JalaliDate.now().toJdn())
                        openAddReminderTrigger = false
                    } else if (openTodayTrigger) {
                        currentTab = 0
                        navigationDateJdn = com.soh3il.core.jalali.JalaliDate.now().toJdn()
                        openTodayTrigger = false
                    } else if (openConverterTrigger) {
                        currentTab = 1
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        AppNavigationBar(currentTab, onTabSelected = { currentTab = it })
                    }
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(modifier = Modifier.padding(innerPadding)) {
                        tabState.SaveableStateProvider(currentTab) {
                            when (currentTab) {
                                0 -> CalendarScreen(
                                    initialMode = remember(context) { UserPreferences.getCalendarMode(context) },
                                    onModeSelected = {
                                        if (UserPreferences.setCalendarMode(context, it)) {
                                            com.soh3il.calendar.widget.CalendarAppWidgetProvider.requestUpdate(context)
                                        }
                                    },
                                    deviceRows = { date, search ->
                                        com.soh3il.calendar.integrations.deviceRows(date, search, deviceRevision, reminders)
                                    },
                                    requestedJdn = navigationDateJdn,
                                    onNavigationHandled = { navigationDateJdn = null },
                                    onDisplayedYearChanged = { birthdaySolarYear = it },
                                    reminders = reminders,
                                    additionalOccasions = contactBirthdays,
                                    birthJdn = birthJdn,
                                    onSetBirthDate = { showBirthDatePicker = true },
                                    onAllDay = { editor = EditorTarget(it.toJdn(), 540, 1440, true) },
                                    onAddAt = { date, minute, duration ->
                                        editor = EditorTarget(date.toJdn(), minute, duration)
                                    },
                                    onAddReminderClick = { editor = EditorTarget(it.toJdn()) },
                                    onReminderClick = { reminder ->
                                        val ref = reminder.device
                                        if (ref != null) openDeviceEntry(context, ref)
                                        else editor = EditorTarget.forReminder(reminder)
                                    },
                                    onToggleReminderCountdown = { reminder ->
                                        coroutineScope.launch { toggleCountdown(context, db, reminder) }
                                    }
                                )
                                1 -> SettingsTab(
                                    context = context,
                                    coroutineScope = coroutineScope,
                                    db = db,
                                    reminders = reminders,
                                    openConverterTrigger = openConverterTrigger,
                                    onConverterHandled = { openConverterTrigger = false },
                                    integrationRefreshVersion = integrationRefreshVersion,
                                    onRefresh = { integrationRefreshVersion++ },
                                    onShowWidgetPicker = { showWidgetPicker = true },
                                    currentTheme = currentTheme,
                                    onThemeSelected = { theme ->
                                        currentTheme = theme
                                        UserPreferences.setTheme(context, theme)
                                        com.soh3il.calendar.widget.CalendarAppWidgetProvider.requestUpdate(this@MainActivity)
                                    },
                                    isAmoled = isAmoled,
                                    onAmoledToggled = { value ->
                                        isAmoled = value
                                        UserPreferences.setAmoled(context, value)
                                        com.soh3il.calendar.widget.CalendarAppWidgetProvider.requestUpdate(this@MainActivity)
                                    },
                                    currentVersion = currentVersion,
                                    syncCalendar = syncCalendar,
                                    contactsPermissionGranted = contactsPermissionGranted,
                                    onRequestContactsPermission = {
                                        requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                )
                            }
                        }

                        if (showWidgetPicker) {
                            com.soh3il.calendar.widget.WidgetPinDialog { showWidgetPicker = false }
                        }

                        editor?.takeIf { it.id == null || editingReminder != null }?.let { target ->
                            androidx.compose.runtime.key(reminderSession) {
                                ReminderEntrySheet(
                                    target = target,
                                    existingReminder = editingReminder,
                                    context = context,
                                    db = db,
                                    coroutineScope = coroutineScope,
                                    snackbarHostState = snackbarHostState,
                                    onDismiss = { editor = null },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        notificationReminderId?.let { outState.putLong("pending_notification_reminder", it) }
        outState.putBoolean("pending_converter", openConverterTrigger)
        widgetDestination?.let {
            outState.putParcelable("pending_widget_navigation", com.soh3il.calendar.widget.WidgetNavigation.intent(this, 0, it))
        }
        super.onSaveInstanceState(outState)
    }

    private fun recoverMissedAlarms() {
        lifecycleScope.launch(Dispatchers.IO) {
            try { com.soh3il.core.scheduler.AlarmScheduler.recoverMissed(applicationContext) }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { android.util.Log.e("AlarmRecovery", "Alarm recovery failed: ${error.javaClass.simpleName}") }
        }
    }

    override fun onResume() {
        super.onResume()
        deviceRevision++
        integrationRefreshVersion++
        recoverMissedAlarms()
        com.soh3il.core.scheduler.LiveIconHelper.updateLiveIcon(this)
        com.soh3il.core.scheduler.MidnightScheduler.scheduleMidnightAlarm(this)
        com.soh3il.calendar.widget.CalendarAppWidgetProvider.requestUpdate(this)
        if (com.soh3il.core.database.preferences.UserPreferences.isPersistentNotificationEnabled(this)) {
            com.soh3il.core.scheduler.PersistentNotificationHelper.updateNotification(this)
        }
    }
}
