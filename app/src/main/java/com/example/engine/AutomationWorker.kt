package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import java.util.concurrent.TimeUnit

class JarvisReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "Ultron Reminder"
        val body = inputData.getString(KEY_BODY) ?: "Your scheduled briefing or task is ready."
        val notificationId = inputData.getInt(KEY_ID, (System.currentTimeMillis() % 100000).toInt())

        ensureChannel(applicationContext)
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ultron_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(notificationId, notification) }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "jarvis_reminders"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_ID = "id"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminder_channel_desc)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun scheduleReminder(context: Context, title: String, body: String, delayMinutes: Long) {
            val data = Data.Builder()
                .putString(KEY_TITLE, title)
                .putString(KEY_BODY, body)
                .putInt(KEY_ID, (System.currentTimeMillis() % 100000).toInt())
                .build()
            val req = OneTimeWorkRequestBuilder<JarvisReminderWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueue(req)
        }

        fun scheduleDailyBriefing(context: Context) {
            val data = Data.Builder()
                .putString(KEY_TITLE, "ULTRON Daily Briefing")
                .putString(KEY_BODY, "Good morning, sir. Tap Ultron AI to review live weather, battery diagnostics, and pending tasks.")
                .putInt(KEY_ID, 7001)
                .build()
            val req = PeriodicWorkRequestBuilder<JarvisReminderWorker>(24, TimeUnit.HOURS)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "jarvis_daily_briefing",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun cancelDailyBriefing(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork("jarvis_daily_briefing")
        }
    }
}
