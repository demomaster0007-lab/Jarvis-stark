package com.example.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CalendarBriefEvent(
    val title: String,
    val startMillis: Long
)

object UltronProactiveBriefEngine {
    const val PREFS_NAME = "ultron_proactive_brief"
    const val KEY_DATE = "last_date"
    const val KEY_COUNT = "daily_count"
    const val MAX_DAILY_NOTIFICATIONS = 3
    const val WORK_NAME = "ultron_proactive_brief_hourly"
    const val CHANNEL_ID = "ultron_proactive_briefs"

    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    fun canSendToday(currentDateKey: String, storedDateKey: String, storedCount: Int): Boolean {
        if (currentDateKey != storedDateKey) return true
        return storedCount < MAX_DAILY_NOTIFICATIONS
    }

    fun recordSentToday(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = todayKey(nowMillis)
        val prevDate = prefs.getString(KEY_DATE, "").orEmpty()
        val prevCount = if (prevDate == today) prefs.getInt(KEY_COUNT, 0) else 0
        prefs.edit()
            .putString(KEY_DATE, today)
            .putInt(KEY_COUNT, prevCount + 1)
            .apply()
    }

    fun getSentCountToday(context: Context, nowMillis: Long = System.currentTimeMillis()): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = todayKey(nowMillis)
        return if (prefs.getString(KEY_DATE, "") == today) prefs.getInt(KEY_COUNT, 0) else 0
    }

    fun buildSuggestionMessage(
        upcomingEvent: CalendarBriefEvent?,
        urgentNotificationCount: Int,
        weather: WeatherReport?,
        nowMillis: Long = System.currentTimeMillis()
    ): String? {
        val parts = mutableListOf<String>()
        if (upcomingEvent != null) {
            val minsAway = ((upcomingEvent.startMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
            val timeStr = SimpleDateFormat("h:mm", Locale.US).format(Date(upcomingEvent.startMillis))
            val leaveStr = SimpleDateFormat("h:mm", Locale.US).format(Date((upcomingEvent.startMillis - 25 * 60_000L).coerceAtLeast(nowMillis)))
            if (minsAway <= 180) {
                parts += "$timeStr ${upcomingEvent.title.take(36)}, approx 25 min travel — $leaveStr e ber hon."
            }
        }
        if (weather != null) {
            val condLower = weather.condition.lowercase(Locale.US)
            if ("rain" in condLower || "drizzle" in condLower || "thunder" in condLower) {
                parts += "${weather.condition} in ${weather.locationName} (${weather.temperatureC.toInt()}°C) — chata niye ber hon."
            } else if (parts.isEmpty() && upcomingEvent != null) {
                parts += "Weather: ${weather.condition} ${weather.temperatureC.toInt()}°C."
            }
        }
        if (urgentNotificationCount > 0) {
            parts += "$urgentNotificationCount ta urgent notification pending ache."
        }
        return parts.joinToString(" ").trim().takeIf { it.isNotBlank() }
    }

    fun readNextCalendarEvent(context: Context, nowMillis: Long = System.currentTimeMillis()): CalendarBriefEvent? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return runCatching {
            val endWindow = nowMillis + 3 * 3600_000L
            val cursor = context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART),
                "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?",
                arrayOf(nowMillis.toString(), endWindow.toString()),
                "${CalendarContract.Events.DTSTART} ASC"
            )
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    val title = c.getString(0)?.trim().orEmpty().ifBlank { "Meeting" }
                    val start = c.getLong(1)
                    CalendarBriefEvent(title, start)
                } else null
            }
        }.getOrNull()
    }

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val req = PeriodicWorkRequestBuilder<UltronProactiveBriefWorker>(1, TimeUnit.HOURS)
            .addTag(WORK_NAME)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "ULTRON Proactive Briefings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Hourly context-aware suggestions (max 3 per day)"
            }
            nm.createNotificationChannel(ch)
        }
    }
}

class UltronProactiveBriefWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = JarvisPreferences(applicationContext).current()
        if (!settings.proactiveEnabled) return Result.success()

        val prefs = applicationContext.getSharedPreferences(UltronProactiveBriefEngine.PREFS_NAME, Context.MODE_PRIVATE)
        val today = UltronProactiveBriefEngine.todayKey()
        val storedDate = prefs.getString(UltronProactiveBriefEngine.KEY_DATE, "").orEmpty()
        val storedCount = prefs.getInt(UltronProactiveBriefEngine.KEY_COUNT, 0)
        if (!UltronProactiveBriefEngine.canSendToday(today, storedDate, storedCount)) {
            return Result.success()
        }

        val event = UltronProactiveBriefEngine.readNextCalendarEvent(applicationContext)
        val urgentCount = runCatching {
            val since = System.currentTimeMillis() - 6 * 3600_000L
            JarvisDatabase.getInstance(applicationContext).notificationLogDao()
                .getRecentSnapshot()
                .count { it.receivedAt >= since && it.priorityScore >= 3 && !it.isSensitiveOtp }
        }.getOrDefault(0)

        val weather = if (UltronOfflineEngine.isInternetAvailable(applicationContext)) {
            runCatching { LiveWebIntelligence().fetchWeatherByIpFallback().getOrNull() }.getOrNull()
        } else null

        val suggestion = UltronProactiveBriefEngine.buildSuggestionMessage(
            upcomingEvent = event,
            urgentNotificationCount = urgentCount,
            weather = weather
        ) ?: return Result.success()

        UltronProactiveBriefEngine.ensureChannel(applicationContext)
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            8801,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(applicationContext, UltronProactiveBriefEngine.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ultron_notification)
            .setContentTitle("ULTRON Suggestion")
            .setContentText(suggestion)
            .setStyle(NotificationCompat.BigTextStyle().bigText(suggestion))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        runCatching {
            nm.notify(8801 + UltronProactiveBriefEngine.getSentCountToday(applicationContext), notif)
            UltronProactiveBriefEngine.recordSentToday(applicationContext)
        }
        return Result.success()
    }
}
