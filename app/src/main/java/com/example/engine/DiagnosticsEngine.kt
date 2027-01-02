package com.example.engine

import android.content.Context
import android.os.Build
import com.example.data.local.DiagnosticEventEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NetworkDiagnosticResult(
    val reachable: Boolean,
    val statusCode: Int,
    val latencyMs: Long,
    val message: String
)

object DiagnosticsEngine {
    private const val CRASH_FILE = "ultron_last_crash.txt"
    private var handlerInstalled = false

    fun installCrashHandler(context: Context) {
        if (handlerInstalled) return
        handlerInstalled = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = buildString {
                    appendLine("TIMESTAMP: $stamp")
                    appendLine("THREAD: ${thread.name}")
                    appendLine("DEVICE: ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})")
                    appendLine("EXCEPTION: ${throwable::class.java.name}: ${throwable.message}")
                    appendLine("--- STACKTRACE ---")
                    appendLine(throwable.stackTraceToString().take(4000))
                }
                File(appCtx.filesDir, CRASH_FILE).writeText(report)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrashReport(context: Context): String? {
        val file = File(context.filesDir, CRASH_FILE)
        return if (file.exists()) runCatching { file.readText() }.getOrNull()?.takeIf { it.isNotBlank() } else null
    }

    fun clearLastCrashReport(context: Context) {
        runCatching { File(context.filesDir, CRASH_FILE).delete() }
    }

    suspend fun testNetworkReachability(): NetworkDiagnosticResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        runCatching {
            val url = URL("https://clients3.google.com/generate_204")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4500
                readTimeout = 4500
                requestMethod = "GET"
                useCaches = false
            }
            val code = conn.responseCode
            conn.disconnect()
            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            NetworkDiagnosticResult(
                reachable = code in 200..299,
                statusCode = code,
                latencyMs = latency,
                message = "HTTP $code • ${latency}ms"
            )
        }.getOrElse { err ->
            val latency = System.currentTimeMillis() - started
            NetworkDiagnosticResult(
                reachable = false,
                statusCode = -1,
                latencyMs = latency,
                message = err.localizedMessage ?: "Unreachable"
            )
        }
    }

    fun classifyErrorRecovery(errorMessage: String): Pair<String, String> {
        val lower = errorMessage.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "Firebase App Check / Auth" to "Ensure Firebase App Check debug token or Play Integrity is active and rebuild."
            "429" in lower || "quota" in lower || "resource_exhausted" in lower ->
                "Rate Limit / Quota" to "Failover to Flash Lite is automatic; wait briefly or switch primary model in AI Settings."
            "timeout" in lower || "deadline" in lower || "unable to resolve host" in lower ->
                "Network Timeout" to "Check Wi-Fi/Cellular connectivity using the Network Ping check."
            "permission" in lower || "security" in lower ->
                "Android Permission" to "Authorize the required permission or SAF folder access in Privacy Center / System Settings."
            else ->
                "Runtime Exception" to "Inspect diagnostic logs or run Gemini link verification."
        }
    }

    fun formatFriendlyBanglaError(errorMessage: String): String {
        val lower = errorMessage.lowercase()
        return when {
            "unable to resolve host" in lower || "no address" in lower || "network" in lower || "offline" in lower || "timeout" in lower || "deadline" in lower ->
                "ইন্টারনেট সংযোগ নেই বা সার্ভার সাড়া দিচ্ছে না। অনুগ্রহ করে Wi-Fi/ডাটা চেক করে আবার চেষ্টা করুন।"
            "429" in lower || "quota" in lower || "resource_exhausted" in lower || "rate limit" in lower ->
                "AI কোটা বা রেট লিমিট শেষ হয়েছে। একটু পরে আবার চেষ্টা করুন অথবা সেটিংস থেকে অন্য মডেল বেছে নিন।"
            "401" in lower || "api key" in lower || "unauthenticated" in lower || "403" in lower || "app check" in lower ->
                "API কী বা অথেনটিকেশন যাচাই করা যায়নি। Settings -> AI Models-এ গিয়ে কী ও App Check পরীক্ষা করুন।"
            "file not found" in lower || "no such file" in lower || "enoent" in lower ->
                "ফাইলটি পাওয়া যায়নি। ফাইলের নাম বা স্টোরেজ পাথ আবার দেখে নিন।"
            "permission" in lower || "security" in lower ->
                "প্রয়োজনীয় পারমিশন দেওয়া হয়নি। Permissions Center থেকে পারমিশন চালু করুন।"
            else ->
                "দুঃখিত, কাজটি সম্পন্ন করা যায়নি: ${errorMessage.take(90)}"
        }
    }

    fun buildDiagnosticJson(
        context: Context,
        telemetry: DeviceTelemetry,
        usage: AiUsageMetrics,
        events: List<DiagnosticEventEntity>
    ): String {
        val root = JSONObject()
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date()))
        root.put("device", JSONObject().apply {
            put("model", telemetry.deviceModel)
            put("androidVersion", telemetry.androidVersion)
            put("batteryPercent", telemetry.batteryPercent)
            put("networkType", telemetry.networkType)
            put("ramAvailableGb", telemetry.ramAvailableGb)
            put("storageAvailableGb", telemetry.storageAvailableGb)
            put("permissions", JSONObject().apply {
                put("mic", telemetry.hasMicPermission)
                put("camera", telemetry.hasCameraPermission)
                put("notifications", telemetry.hasNotificationPermission)
                put("location", telemetry.hasLocationPermission)
                put("notificationListener", telemetry.hasNotificationListener)
                put("writeSettings", telemetry.canWriteSettings)
            })
        })
        root.put("aiUsage", JSONObject().apply {
            put("totalRequests", usage.totalRequests)
            put("failedRequests", usage.failedRequests)
            put("promptTokens", usage.promptTokens)
            put("outputTokens", usage.outputTokens)
            put("avgLatencyMs", usage.avgLatencyMs)
            put("lastModelUsed", usage.lastModelUsed)
            put("lastAgentUsed", usage.lastAgentUsed.code)
        })
        root.put("lastCrash", readLastCrashReport(context) ?: "None")
        root.put("events", JSONArray().apply {
            events.take(60).forEach { ev ->
                put(JSONObject().apply {
                    put("category", ev.category)
                    put("severity", ev.severity)
                    put("title", ev.title)
                    put("details", ev.details)
                    put("timestamp", ev.timestamp)
                })
            }
        })
        return root.toString(2)
    }
}
