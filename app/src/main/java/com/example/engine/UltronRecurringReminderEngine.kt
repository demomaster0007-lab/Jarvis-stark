package com.example.engine

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RecurringReminderSpec(
    val title: String,
    val hour: Int,
    val minute: Int,
    val frequency: String // "DAILY" | "WEEKDAYS" | "WEEKLY"
) {
    val timeFormatted: String
        get() = String.format(Locale.US, "%02d:%02d", hour, minute)
}

data class RecurringReminderItem(
    val id: String,
    val title: String,
    val hour: Int,
    val minute: Int,
    val frequency: String,
    val workName: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    val timeFormatted: String
        get() = String.format(Locale.US, "%02d:%02d", hour, minute)
}

object UltronRecurringReminderEngine {
    const val PREFS_NAME = "ultron_recurring_reminders"
    const val KEY_ITEMS_JSON = "items_json"
    const val WORK_TAG = "ultron_recurring_reminder"
    const val WORK_NAME_PREFIX = "ultron_recurring_"

    private val SUPPORTED_FREQUENCIES = setOf("DAILY", "WEEKDAYS", "WEEKLY")

    fun parsePayload(raw: String): Result<RecurringReminderSpec> = runCatching {
        val parts = raw.split("::").map { it.trim() }
        require(parts.size >= 2) {
            "Use format title::HH:MM::DAILY|WEEKDAYS|WEEKLY"
        }
        val title = parts[0]
        require(title.isNotBlank()) { "Reminder title cannot be empty" }

        val timeMatch = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(parts[1])
            ?: throw IllegalArgumentException("Invalid time '${parts[1]}' (expected HH:MM)")
        val hour = timeMatch.groupValues[1].toInt()
        val minute = timeMatch.groupValues[2].toInt()
        require(hour in 0..23 && minute in 0..59) { "Time out of range: ${parts[1]}" }

        val rawFreq = parts.getOrNull(2)?.uppercase(Locale.US).orEmpty().ifBlank { "DAILY" }
        val freq = when (rawFreq) {
            "DAILY", "EVERYDAY", "EVERY DAY", "PROTIDIN" -> "DAILY"
            "WEEKDAYS", "WEEKDAY", "MON-FRI", "WORKDAYS" -> "WEEKDAYS"
            "WEEKLY", "EVERY WEEK" -> "WEEKLY"
            else -> throw IllegalArgumentException("Frequency must be DAILY, WEEKDAYS, or WEEKLY (got '$rawFreq')")
        }
        require(freq in SUPPORTED_FREQUENCIES) { "Unsupported frequency: $freq" }

        RecurringReminderSpec(
            title = title,
            hour = hour,
            minute = minute,
            frequency = freq
        )
    }

    fun computeInitialDelayMillis(
        hour: Int,
        minute: Int,
        frequency: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        if (frequency.equals("WEEKDAYS", ignoreCase = true)) {
            while (!shouldFireOnDayOfWeek("WEEKDAYS", cal.get(Calendar.DAY_OF_WEEK))) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (cal.timeInMillis - nowMillis).coerceAtLeast(1_000L)
    }

    fun shouldFireOnDayOfWeek(frequency: String, calendarDayOfWeek: Int): Boolean {
        return when (frequency.uppercase(Locale.US)) {
            "WEEKDAYS" -> calendarDayOfWeek != Calendar.SATURDAY && calendarDayOfWeek != Calendar.SUNDAY
            else -> true
        }
    }

    fun buildWorkName(title: String): String {
        val slug = title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "reminder" }
        return "$WORK_NAME_PREFIX$slug"
    }

    fun schedule(
        context: Context,
        spec: RecurringReminderSpec
    ): Result<RecurringReminderItem> = runCatching {
        val workName = buildWorkName(spec.title)
        val notifId = (workName.hashCode() and 0x7FFF) + 9000
        val initialDelayMs = computeInitialDelayMillis(spec.hour, spec.minute, spec.frequency)
        val intervalDays = if (spec.frequency == "WEEKLY") 7L else 1L

        val data = Data.Builder()
            .putString(JarvisReminderWorker.KEY_TITLE, "ULTRON Recurring Reminder")
            .putString(JarvisReminderWorker.KEY_BODY, "${spec.title} (${spec.timeFormatted} • ${spec.frequency})")
            .putInt(JarvisReminderWorker.KEY_ID, notifId)
            .putBoolean(JarvisReminderWorker.KEY_WEEKDAYS_ONLY, spec.frequency == "WEEKDAYS")
            .build()

        val request = PeriodicWorkRequestBuilder<JarvisReminderWorker>(intervalDays, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(WORK_TAG)
            .addTag(workName)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            workName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )

        val item = RecurringReminderItem(
            id = workName,
            title = spec.title,
            hour = spec.hour,
            minute = spec.minute,
            frequency = spec.frequency,
            workName = workName
        )
        upsertItem(context, item)
        item
    }

    fun listItems(context: Context): List<RecurringReminderItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ITEMS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    val workName = o.optString("workName").trim()
                    if (title.isBlank() || workName.isBlank()) continue
                    add(
                        RecurringReminderItem(
                            id = o.optString("id", workName),
                            title = title,
                            hour = o.optInt("hour", 9).coerceIn(0, 23),
                            minute = o.optInt("minute", 0).coerceIn(0, 59),
                            frequency = o.optString("frequency", "DAILY").uppercase(Locale.US),
                            workName = workName,
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedWith(compareBy({ it.hour }, { it.minute }, { it.title.lowercase(Locale.US) }))
        }.getOrDefault(emptyList())
    }

    fun formatList(items: List<RecurringReminderItem>): String {
        if (items.isEmpty()) return "No active recurring reminders."
        return buildString {
            appendLine("Active recurring reminders (${items.size}):")
            items.forEachIndexed { idx, item ->
                appendLine("${idx + 1}. ${item.title} — ${item.timeFormatted} (${item.frequency})")
            }
        }.trim()
    }

    fun cancelByTitle(context: Context, titleQuery: String): Result<RecurringReminderItem> = runCatching {
        val cleanQuery = titleQuery.trim()
        require(cleanQuery.isNotBlank()) { "Reminder title required to cancel" }
        val items = listItems(context)
        val matched = items.firstOrNull { it.title.equals(cleanQuery, ignoreCase = true) }
            ?: items.firstOrNull { it.title.contains(cleanQuery, ignoreCase = true) }
            ?: throw NoSuchElementException("No recurring reminder found matching '$cleanQuery'")

        WorkManager.getInstance(context).cancelUniqueWork(matched.workName)
        val remaining = items.filterNot { it.workName == matched.workName }
        saveItems(context, remaining)
        matched
    }

    private fun upsertItem(context: Context, item: RecurringReminderItem) {
        val next = listItems(context).filterNot { it.workName == item.workName } + item
        saveItems(context, next)
    }

    private fun saveItems(context: Context, items: List<RecurringReminderItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("hour", item.hour)
                    put("minute", item.minute)
                    put("frequency", item.frequency)
                    put("workName", item.workName)
                    put("createdAt", item.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS_JSON, arr.toString())
            .apply()
    }
}
