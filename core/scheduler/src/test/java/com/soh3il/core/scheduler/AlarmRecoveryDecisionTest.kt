package com.soh3il.core.scheduler

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRecoveryDecisionTest {

    @Test
    fun overdueAlarmIsCoalescedOnlyWhenNotificationsCanPost() {
        assertTrue(AlarmScheduler.shouldCoalesceOverdue(recorded = 500L, now = 1_000L, canPostReminders = true))
        assertFalse(AlarmScheduler.shouldCoalesceOverdue(recorded = 500L, now = 1_000L, canPostReminders = false))
        assertFalse(AlarmScheduler.shouldCoalesceOverdue(recorded = 0L, now = 1_000L, canPostReminders = true))
    }

    @Test
    fun lostPendingAlarmIsRearmedEvenWithFutureRecordedTime() {
        assertTrue(AlarmScheduler.shouldRearmMissing(recorded = 2_000L, hasPending = false))
    }

    @Test
    fun liveFutureAlarmIsNotDuplicated() {
        assertFalse(AlarmScheduler.shouldRearmMissing(recorded = 2_000L, hasPending = true))
    }

    @Test
    fun neverRecordedAlarmIsSeeded() {
        assertTrue(AlarmScheduler.shouldRearmMissing(recorded = 0L, hasPending = true))
    }
}
