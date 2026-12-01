package com.englishcoachai.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Duration

/** Action « Plus tard » : déplace la séance d'une heure. */
class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifications.cancelShown(context)
        ReminderScheduler(context.applicationContext).snooze(Duration.ofHours(1))
    }
}
