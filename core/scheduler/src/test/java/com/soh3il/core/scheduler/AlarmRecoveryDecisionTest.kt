package com.soh3il.core.scheduler

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRecoveryDecisionTest {

    @Test
    fun lostPendingAlarmIsRearmedEvenWithFutureRecordedTime() {
        assertTrue(
            AlarmScheduler.shouldArmRecovery(
                recorded = 2_000L,
                now = 1_000L,
                hasPending = false,
                canPostReminders = true
            )
        )
    }

    @Test
    fun liveFutureAlarmIsNotDuplicated() {
        assertFalse(
            AlarmScheduler.shouldArmRecovery(
                recorded = 2_000L,
                now = 1_000L,
                hasPending = true,
                canPostReminders = true
            )
        )
    }

    @Test
    fun overdueAlarmIsRearmedOnlyWhenNotificationsCanPost() {
        assertTrue(AlarmScheduler.shouldArmRecovery(500L, 1_000L, hasPending = true, canPostReminders = true))
        assertFalse(AlarmScheduler.shouldArmRecovery(500L, 1_000L, hasPending = true, canPostReminders = false))
    }

    @Test
    fun neverRecordedAlarmIsSeeded() {
        assertTrue(AlarmScheduler.shouldArmRecovery(0L, 1_000L, hasPending = true, canPostReminders = false))
    }
}
