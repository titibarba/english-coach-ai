package com.englishcoachai.core.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    private val wm get() = WorkManager.getInstance(context)

    /** Programme un rappel quotidien à l'heure choisie (remplace le précédent). */
    fun scheduleDaily(hour: Int, minute: Int, now: LocalDateTime = LocalDateTime.now()) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelay(hour, minute, now).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .build()
        wm.enqueueUniquePeriodicWork(DAILY_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Déplace la séance du jour : nouveau rappel ponctuel après le délai choisi. */
    fun snooze(delay: Duration) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS).addTag(TAG).build()
        wm.enqueueUniqueWork(SNOOZE_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel() {
        wm.cancelUniqueWork(DAILY_WORK)
        wm.cancelUniqueWork(SNOOZE_WORK)
    }

    companion object {
        const val TAG = "daily_reminder"
        const val DAILY_WORK = "daily_reminder_work"
        const val SNOOZE_WORK = "snooze_reminder_work"

        fun initialDelay(hour: Int, minute: Int, now: LocalDateTime): Duration {
            var target = now.toLocalDate().atTime(LocalTime.of(hour, minute))
            if (!target.isAfter(now)) target = target.plusDays(1)
            return Duration.between(now, target)
        }
    }
}
