package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CachedChatReply(
    val userPrompt: String,
    val reply: String,
    val timestampMillis: Long
)

sealed class OfflineLocalQuery {
    data object CurrentTime : OfflineLocalQuery()
    data object BatteryStatus : OfflineLocalQuery()
    data class SaveNote(val text: String) : OfflineLocalQuery()
    data object ListNotes : OfflineLocalQuery()
    data class SaveMemory(val fact: String) : OfflineLocalQuery()
    data object ListMemory : OfflineLocalQuery()
    data object ShowCachedReplies : OfflineLocalQuery()
}

object UltronOfflineEngine {
    const val OFFLINE_REPLY_TEXT = "offline, internet lagbe"
    const val PREFS_NAME = "ultron_offline_cache"
    const val KEY_LAST_REPLIES = "last_replies_json"
    const val MAX_CACHED_REPLIES = 10

    fun isInternetAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return hasUsableInternet(
            hasInternetCapability = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        )
    }

    fun hasUsableInternet(hasInternetCapability: Boolean, hasTransport: Boolean): Boolean {
        return hasInternetCapability && hasTransport
    }

    fun parseOfflineQuery(rawInput: String): OfflineLocalQuery? {
        val trimmed = rawInput.trim()
        val lower = trimmed.lowercase(Locale.US)

        if (Regex("\\b(cached|offline)\\s+(repl(y|ies)|cache|history)\\b").containsMatchIn(lower)) {
            return OfflineLocalQuery.ShowCachedReplies
        }
        if (Regex("\\b(what\\s+time|current\\s+time|time\\s+now|koyta\\s+baje|koita\\s+baje|somoy\\s+koto|today.?s?\\s+date|what\\s+date|ajke\\s+ki\\s+bar|aaj\\s+ki\\s+tarikh|kitna\\s+baja)\\b|^time$|^date$").containsMatchIn(lower)) {
            return OfflineLocalQuery.CurrentTime
        }
        if (Regex("\\b(battery|charge\\s*level|charging\\s*status|battery\\s*koto|power\\s*level)\\b|^battery$").containsMatchIn(lower)) {
            return OfflineLocalQuery.BatteryStatus
        }
        if (Regex("\\b(list|show|read|get)\\s+(my\\s+)?notes?\\b|^notes?$").containsMatchIn(lower)) {
            return OfflineLocalQuery.ListNotes
        }
        val noteMatch = Regex("^(?:save\\s+note|add\\s+note|write\\s+note|take\\s+note|note)\\s*[:\\-]?\\s+(.+)$", RegexOption.IGNORE_CASE).find(trimmed)
        if (noteMatch != null && noteMatch.groupValues[1].isNotBlank()) {
            return OfflineLocalQuery.SaveNote(noteMatch.groupValues[1].trim())
        }
        if (Regex("\\b(what\\s+do\\s+you\\s+remember|show\\s+memory|list\\s+memory|saved\\s+memories|my\\s+memory)\\b|^memory$").containsMatchIn(lower)) {
            return OfflineLocalQuery.ListMemory
        }
        val memMatch = Regex("^(?:remember(?:\\s+that)?|save\\s+memory|memory)\\s*[:\\-]?\\s+(.+)$", RegexOption.IGNORE_CASE).find(trimmed)
        if (memMatch != null && memMatch.groupValues[1].isNotBlank()) {
            return OfflineLocalQuery.SaveMemory(memMatch.groupValues[1].trim())
        }
        return null
    }

    fun formatCurrentTimeAndDate(nowMillis: Long = System.currentTimeMillis()): String {
        val date = Date(nowMillis)
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).format(date)
        val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(date)
        return "Time: $timeFmt | Date: $dateFmt"
    }

    fun cacheReply(
        context: Context,
        userPrompt: String,
        reply: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        val cleanReply = reply.trim()
        if (cleanReply.isBlank() || cleanReply == OFFLINE_REPLY_TEXT) return
        val existing = getCachedReplies(context).toMutableList()
        existing.add(
            CachedChatReply(
                userPrompt = userPrompt.trim().take(160),
                reply = cleanReply.take(800),
                timestampMillis = timestampMillis
            )
        )
        val trimmedList = existing.takeLast(MAX_CACHED_REPLIES)
        saveCachedReplies(context, trimmedList)
    }

    fun getCachedReplies(context: Context): List<CachedChatReply> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_REPLIES, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val reply = o.optString("reply").trim()
                    if (reply.isBlank()) continue
                    add(
                        CachedChatReply(
                            userPrompt = o.optString("userPrompt"),
                            reply = reply,
                            timestampMillis = o.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun formatCachedReplies(items: List<CachedChatReply>): String {
        if (items.isEmpty()) return "No cached chat replies yet."
        return buildString {
            appendLine("Last ${items.size} cached reply(ies):")
            items.asReversed().forEachIndexed { idx, item ->
                val promptPreview = item.userPrompt.ifBlank { "(prompt)" }.take(45)
                val replyPreview = item.reply.replace("\n", " ").take(90)
                appendLine("${idx + 1}. $promptPreview -> $replyPreview")
            }
        }.trim()
    }

    fun clearCache(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_REPLIES)
            .apply()
    }

    private fun saveCachedReplies(context: Context, items: List<CachedChatReply>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("userPrompt", item.userPrompt)
                    put("reply", item.reply)
                    put("timestampMillis", item.timestampMillis)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_REPLIES, arr.toString())
            .apply()
    }
}
