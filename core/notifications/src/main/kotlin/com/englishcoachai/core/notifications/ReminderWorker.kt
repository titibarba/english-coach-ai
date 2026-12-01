package com.englishcoachai.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.LocalDate

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Notifications.showReminder(applicationContext)
        return Result.success()
    }
}

object Notifications {
    const val CHANNEL_ID = "daily_practice"
    private const val NOTIFICATION_ID = 1001

    /** Messages bienveillants : on encourage la constance, sans jamais culpabiliser. */
    val MESSAGES = listOf(
        "Votre séance d'anglais vous attend. Même 10 minutes font une différence.",
        "Prêt pour un peu de pratique ? Quelques mots de vocabulaire suffisent pour aujourd'hui.",
        "C'est le moment idéal pour une courte conversation avec votre professeur.",
        "Chaque séance compte, peu importe sa durée. On s'y met ?",
        "Un petit pas aujourd'hui, une grande aisance demain.",
    )

    fun messageFor(date: LocalDate): String = MESSAGES[(date.dayOfYear) % MESSAGES.size]

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Rappel de pratique quotidienne", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Rappel quotidien pour votre séance d'anglais" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun showReminder(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launch?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        val snooze = PendingIntent.getBroadcast(
            context, 1, Intent(context, SnoozeReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("English Coach AI")
            .setContentText(messageFor(LocalDate.now()))
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageFor(LocalDate.now())))
            .setContentIntent(contentIntent)
            .addAction(0, "Plus tard (1 h)", snooze)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun cancelShown(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
}
