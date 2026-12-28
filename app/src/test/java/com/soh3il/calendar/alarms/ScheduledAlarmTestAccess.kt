package com.soh3il.calendar.alarms

import android.app.PendingIntent
import android.content.Intent
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm

// Robolectric 4.18.1 exposes no getter for the actual pending intent. Firing the
// alarm to inspect it would change the schedule and invalidate cancellation tests.
internal val ScheduledAlarm.broadcast: PendingIntent
    @Suppress("DEPRECATION")
    get() = requireNotNull(operation) { "Expected a PendingIntent alarm, got a listener" }

internal val ScheduledAlarm.broadcastIntent: Intent
    get() = shadowOf(broadcast).savedIntent
