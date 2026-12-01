package com.englishcoachai.core.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class ReminderSchedulerTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test fun delayTargetsTodayOrTomorrow() {
        val now = LocalDateTime.of(2026, 11, 30, 17, 0)
        assertEquals(Duration.ofHours(1), ReminderScheduler.initialDelay(18, 0, now))
        assertEquals(Duration.ofHours(23), ReminderScheduler.initialDelay(16, 0, now))
        assertEquals(Duration.ofHours(24), ReminderScheduler.initialDelay(17, 0, now))
    }

    @Test fun scheduleAndCancel() {
        val s = ReminderScheduler(context)
        s.scheduleDaily(18, 30)
        val wm = WorkManager.getInstance(context)
        assertEquals(WorkInfo.State.ENQUEUED, wm.getWorkInfosForUniqueWork(ReminderScheduler.DAILY_WORK).get().single().state)
        s.snooze(Duration.ofHours(1))
        assertEquals(1, wm.getWorkInfosForUniqueWork(ReminderScheduler.SNOOZE_WORK).get().size)
        s.cancel()
        assertTrue(wm.getWorkInfosForUniqueWork(ReminderScheduler.DAILY_WORK).get().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test fun messagesNeverGuiltTrip() {
        val forbidden = listOf("raté", "manqué", "échec", "oublié", "honte", "déçu")
        Notifications.MESSAGES.forEach { m -> forbidden.forEach { w -> assertFalse("« $w » dans « $m »", m.contains(w, ignoreCase = true)) } }
    }
}
