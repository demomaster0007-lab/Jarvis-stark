package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import java.util.concurrent.TimeUnit

class JarvisReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "Ultron Reminder"
        val body = inputData.getString(KEY_BODY) ?: "Your scheduled briefing or task is ready."
        val commandText = inputData.getString(KEY_SCHEDULED_COMMAND).orEmpty()
        val weekdaysOnly = inputData.getBoolean(KEY_WEEKDAYS_ONLY, false)
        if (weekdaysOnly) {
            val dow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
            if (!UltronRecurringReminderEngine.shouldFireOnDayOfWeek("WEEKDAYS", dow)) {
                return Result.success()
            }
        }
        val notificationId = inputData.getInt(KEY_ID, (System.currentTimeMillis() % 100000).toInt())

        ensureChannel(applicationContext)
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (commandText.isNotBlank()) {
                putExtra(EXTRA_RUN_COMMAND, commandText)
            }
        }
        val contentPending = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ultron_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPending)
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
        const val KEY_SCHEDULED_COMMAND = "scheduled_command"
        const val KEY_WEEKDAYS_ONLY = "weekdays_only"
        const val EXTRA_RUN_COMMAND = "extra_ultron_scheduled_command"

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

        fun scheduleCommandWork(context: Context, commandText: String, delayMinutes: Long) {
            val data = Data.Builder()
                .putString(KEY_TITLE, "Scheduled ULTRON Command Ready")
                .putString(KEY_BODY, "Tap to execute: $commandText")
                .putString(KEY_SCHEDULED_COMMAND, commandText)
                .putInt(KEY_ID, (System.currentTimeMillis() % 100000).toInt())
                .build()
            val req = OneTimeWorkRequestBuilder<JarvisReminderWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(data)
                .addTag("ultron_scheduled_cmd")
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

object AutomationConditionEvaluator {
    fun evaluate(
        conditionType: String,
        batteryPercent: Int,
        isCharging: Boolean,
        isWifiConnected: Boolean
    ): Pair<Boolean, String> {
        return when (conditionType.uppercase()) {
            "CHARGING" -> isCharging to if (isCharging) "Device is charging." else "Skipped: device is not charging."
            "BATTERY_ABOVE_30" -> (batteryPercent >= 30) to if (batteryPercent >= 30) "Battery $batteryPercent% >= 30%." else "Skipped: battery $batteryPercent% < 30%."
            "BATTERY_LOW" -> (batteryPercent <= 25) to if (batteryPercent <= 25) "Battery $batteryPercent% <= 25%." else "Skipped: battery $batteryPercent% > 25%."
            "WIFI_CONNECTED" -> isWifiConnected to if (isWifiConnected) "Wi-Fi connected." else "Skipped: Wi-Fi disconnected."
            else -> true to "No condition restriction."
        }
    }

    fun isWifiConnectedNow(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun readBatteryState(context: Context): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 50
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }
}
