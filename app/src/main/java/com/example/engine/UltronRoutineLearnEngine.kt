package com.example.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AutomationEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.UsageEventEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RoutineSuggestion(
    val id: String,
    val hourOfDay: Int,
    val appLabels: List<String>,
    val packageNames: List<String>,
    val repeatedCommand: String?,
    val message: String,
    val proposedAutomationName: String
)

object UltronRoutineLearnEngine {
    const val PREFS_NAME = "ultron_routine_learn"
    const val KEY_SUGGESTION_JSON = "pending_suggestion"
    const val WORK_NAME = "ultron_routine_learn_weekly"

    fun analyzeWeeklyPatterns(
        events: List<UsageEventEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): RoutineSuggestion? {
        val cutoff = nowMillis - 7L * 24L * 3600_000L
        val recent = events.filter { it.timestamp >= cutoff }
        if (recent.isEmpty()) return null

        // Group app opens by hour of day and count distinct days or repeated hits
        val appOpensByHour = recent
            .filter { it.kind == "APP_OPEN" && it.packageName.isNotBlank() }
            .groupBy { it.hourOfDay }

        val bestAppCluster = appOpensByHour.entries
            .map { (hour, list) ->
                val topApps = list.groupBy { it.packageName }
                    .entries
                    .sortedByDescending { it.value.size }
                    .filter { it.value.size >= 2 }
                    .take(3)
                Triple(hour, topApps, topApps.sumOf { it.value.size })
            }
            .filter { it.second.isNotEmpty() && it.third >= 3 }
            .maxByOrNull { it.third }

        if (bestAppCluster != null) {
            val (hour, topApps, _) = bestAppCluster
            val labels = topApps.map { it.value.first().appLabel.ifBlank { it.key.substringAfterLast('.') } }
            val pkgs = topApps.map { it.key }
            val timeStr = String.format(Locale.US, "%02d:00", hour)
            val msg = if (labels.size >= 2) {
                "Protidin $timeStr e ei ${labels.size} ta app kholen (${labels.joinToString(", ")}) — ek command e kholbo?"
            } else {
                "Protidin $timeStr e ${labels.first()} beshi kholen — auto shortcut rule banabo?"
            }
            return RoutineSuggestion(
                id = "routine_app_$hour",
                hourOfDay = hour,
                appLabels = labels,
                packageNames = pkgs,
                repeatedCommand = null,
                message = msg,
                proposedAutomationName = "$timeStr Routine: ${labels.joinToString(" + ").take(36)}"
            )
        }

        // Fallback: repeated voice/text commands at the same hour
        val cmdCluster = recent
            .filter { it.kind == "COMMAND" && it.detail.isNotBlank() }
            .groupBy { it.hourOfDay to it.detail.trim().lowercase(Locale.US) }
            .entries
            .maxByOrNull { it.value.size }

        if (cmdCluster != null && cmdCluster.value.size >= 3) {
            val (hour, cmd) = cmdCluster.key
            val timeStr = String.format(Locale.US, "%02d:00", hour)
            return RoutineSuggestion(
                id = "routine_cmd_$hour",
                hourOfDay = hour,
                appLabels = emptyList(),
                packageNames = emptyList(),
                repeatedCommand = cmd,
                message = "Protidin $timeStr e \"$cmd\" command chalan — automation rule banabo?",
                proposedAutomationName = "$timeStr Auto: ${cmd.take(30)}"
            )
        }
        return null
    }

    fun toAutomationRule(suggestion: RoutineSuggestion): AutomationEntity {
        val timeStr = String.format(Locale.US, "%02d:00", suggestion.hourOfDay)
        val actionType = if (suggestion.packageNames.isNotEmpty()) "OPEN_APP" else "ANNOUNCE"
        val param = if (suggestion.packageNames.isNotEmpty()) {
            suggestion.packageNames.joinToString(",")
        } else {
            suggestion.repeatedCommand.orEmpty()
        }
        return AutomationEntity(
            name = suggestion.proposedAutomationName,
            triggerType = "DAILY_BRIEFING",
            actionType = actionType,
            parameter = param,
            scheduledTime = timeStr,
            isEnabled = true
        )
    }

    fun savePendingSuggestion(context: Context, suggestion: RoutineSuggestion?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (suggestion == null) {
            prefs.edit().remove(KEY_SUGGESTION_JSON).apply()
            return
        }
        val json = JSONObject().apply {
            put("id", suggestion.id)
            put("hourOfDay", suggestion.hourOfDay)
            put("appLabels", JSONArray().apply { suggestion.appLabels.forEach { put(it) } })
            put("packageNames", JSONArray().apply { suggestion.packageNames.forEach { put(it) } })
            put("repeatedCommand", suggestion.repeatedCommand ?: "")
            put("message", suggestion.message)
            put("proposedAutomationName", suggestion.proposedAutomationName)
        }.toString()
        prefs.edit().putString(KEY_SUGGESTION_JSON, json).apply()
    }

    fun loadPendingSuggestion(context: Context): RoutineSuggestion? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SUGGESTION_JSON, null)
            .orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val labelsArr = o.optJSONArray("appLabels") ?: JSONArray()
            val pkgsArr = o.optJSONArray("packageNames") ?: JSONArray()
            RoutineSuggestion(
                id = o.optString("id"),
                hourOfDay = o.optInt("hourOfDay", 9),
                appLabels = (0 until labelsArr.length()).mapNotNull { labelsArr.optString(it).takeIf(String::isNotBlank) },
                packageNames = (0 until pkgsArr.length()).mapNotNull { pkgsArr.optString(it).takeIf(String::isNotBlank) },
                repeatedCommand = o.optString("repeatedCommand").takeIf(String::isNotBlank),
                message = o.optString("message"),
                proposedAutomationName = o.optString("proposedAutomationName")
            )
        }.getOrNull()
    }

    fun scheduleWeekly(context: Context) {
        val req = PeriodicWorkRequestBuilder<UltronRoutineLearnWorker>(7, TimeUnit.DAYS)
            .addTag(WORK_NAME)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            req
        )
    }
}

class UltronRoutineLearnWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val db = JarvisDatabase.getInstance(applicationContext)
        val events = db.usageEventDao().getRecentSnapshot(500)
        val suggestion = UltronRoutineLearnEngine.analyzeWeeklyPatterns(events)
        if (suggestion != null) {
            UltronRoutineLearnEngine.savePendingSuggestion(applicationContext, suggestion)
        }
        return Result.success()
    }
}
