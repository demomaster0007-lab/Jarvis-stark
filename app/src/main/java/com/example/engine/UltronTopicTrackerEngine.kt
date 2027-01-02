package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class NewsRssItem(
    val title: String,
    val link: String,
    val pubDate: String
)

data class TrackedTopic(
    val topic: String,
    val lastSeenLink: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

object UltronTopicTrackerEngine {
    const val PREFS_NAME = "ultron_topic_tracker"
    const val KEY_TOPICS_JSON = "tracked_topics"
    const val WORK_NAME = "ultron_topic_tracker_periodic"
    const val CHANNEL_ID = "ultron_topic_updates"

    private val ITEM_REGEX = Regex("<item>([\\s\\S]*?)</item>", RegexOption.IGNORE_CASE)
    private val TITLE_REGEX = Regex("<title>(?:<!\\[CDATA\\[)?([\\s\\S]*?)(?:]]>)?</title>", RegexOption.IGNORE_CASE)
    private val LINK_REGEX = Regex("<link>([\\s\\S]*?)</link>", RegexOption.IGNORE_CASE)
    private val PUB_DATE_REGEX = Regex("<pubDate>([\\s\\S]*?)</pubDate>", RegexOption.IGNORE_CASE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun parseGoogleNewsRss(xml: String, maxItems: Int = 5): List<NewsRssItem> {
        if (xml.isBlank()) return emptyList()
        return ITEM_REGEX.findAll(xml).take(maxItems.coerceIn(1, 10)).mapNotNull { match ->
            val block = match.groupValues[1]
            val title = LiveWebIntelligence.unescapeHtml(TITLE_REGEX.find(block)?.groupValues?.get(1).orEmpty()).trim()
            val link = LiveWebIntelligence.unescapeHtml(LINK_REGEX.find(block)?.groupValues?.get(1).orEmpty()).trim()
            val pubDate = PUB_DATE_REGEX.find(block)?.groupValues?.get(1).orEmpty().trim()
            if (title.isBlank() || link.isBlank()) null else NewsRssItem(title, link, pubDate)
        }.toList()
    }

    suspend fun fetchTopicHeadlines(topic: String, maxItems: Int = 5): Result<List<NewsRssItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = topic.trim()
                require(clean.isNotBlank()) { "Topic cannot be empty." }
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val url = "https://news.google.com/rss/search?q=$encoded&hl=en-IN&gl=IN&ceid=IN:en"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "UltronAI-Android/1.0")
                    .get()
                    .build()
                val xml = client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Google News RSS HTTP ${res.code}")
                    res.body?.string().orEmpty()
                }
                parseGoogleNewsRss(xml, maxItems)
            }
        }

    fun listTrackedTopics(context: Context): List<TrackedTopic> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOPICS_JSON, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val topic = o.optString("topic").trim()
                    if (topic.isNotBlank()) {
                        add(
                            TrackedTopic(
                                topic = topic,
                                lastSeenLink = o.optString("lastSeenLink"),
                                addedAt = o.optLong("addedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun upsertTopic(context: Context, topic: String, lastSeenLink: String = "") {
        val clean = topic.trim()
        if (clean.isBlank()) return
        val existing = listTrackedTopics(context).filterNot { it.topic.equals(clean, ignoreCase = true) }
        val next = existing + TrackedTopic(topic = clean, lastSeenLink = lastSeenLink)
        saveTopics(context, next)
        schedulePeriodicCheck(context)
    }

    fun removeTopic(context: Context, topic: String): Boolean {
        val items = listTrackedTopics(context)
        val remaining = items.filterNot { it.topic.equals(topic.trim(), ignoreCase = true) }
        if (remaining.size == items.size) return false
        saveTopics(context, remaining)
        if (remaining.isEmpty()) {
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
        }
        return true
    }

    fun schedulePeriodicCheck(context: Context) {
        val req = PeriodicWorkRequestBuilder<UltronTopicTrackerWorker>(3, TimeUnit.HOURS)
            .addTag(WORK_NAME)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "ULTRON Topic Tracker",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(ch)
        }
    }

    private fun saveTopics(context: Context, items: List<TrackedTopic>) {
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("topic", t.topic)
                    put("lastSeenLink", t.lastSeenLink)
                    put("addedAt", t.addedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOPICS_JSON, arr.toString())
            .apply()
    }
}

class UltronTopicTrackerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (!UltronOfflineEngine.isInternetAvailable(applicationContext)) return Result.success()
        val topics = UltronTopicTrackerEngine.listTrackedTopics(applicationContext)
        if (topics.isEmpty()) return Result.success()

        UltronTopicTrackerEngine.ensureChannel(applicationContext)
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        topics.take(5).forEachIndexed { idx, tracked ->
            val latest = UltronTopicTrackerEngine.fetchTopicHeadlines(tracked.topic, maxItems = 1)
                .getOrNull()?.firstOrNull() ?: return@forEachIndexed
            if (latest.link != tracked.lastSeenLink) {
                UltronTopicTrackerEngine.upsertTopic(applicationContext, tracked.topic, latest.link)
                val intent = Intent(applicationContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val pi = PendingIntent.getActivity(
                    applicationContext,
                    8900 + idx,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notif = NotificationCompat.Builder(applicationContext, UltronTopicTrackerEngine.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_ultron_notification)
                    .setContentTitle("News: ${tracked.topic}")
                    .setContentText(latest.title)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(latest.title))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build()
                runCatching { nm.notify(8900 + idx, notif) }
            }
        }
        return Result.success()
    }
}
