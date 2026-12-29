package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.net.URLEncoder

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

sealed interface LocalNativeCommand {
    data class OpenApp(val target: String) : LocalNativeCommand
    data class SetFlashlight(val turnOn: Boolean) : LocalNativeCommand
    data class AdjustVolume(val mode: String) : LocalNativeCommand // UP | DOWN | MUTE | MAX
    data class SetTimer(val seconds: Int, val label: String) : LocalNativeCommand
    data class OpenSettingsPanel(val action: String, val label: String) : LocalNativeCommand
    data class MediaControl(val key: String) : LocalNativeCommand // PLAY_PAUSE | NEXT | PREVIOUS | STOP
    data class SearchYouTube(val query: String) : LocalNativeCommand
    data class SearchWeb(val query: String) : LocalNativeCommand
    data object ReadDeviceStatus : LocalNativeCommand
    data object CheckNotifications : LocalNativeCommand
    data object AnalyzeScreen : LocalNativeCommand
    data object FindDuplicates : LocalNativeCommand
    data object CancelActiveTask : LocalNativeCommand
    data object StopVoiceOutput : LocalNativeCommand
}

object AutonomousCommandParser {
    private val OPEN_APP_REGEX = Regex(
        "^(?:please\\s+)?(?:open|launch|start|run)\\s+(.+?)$|^(.+?)\\s+(?:kholo|khulo|khol|chalu karo|chalu koro|open koro|open karo|খোলো|চালু করো|खोलो)$",
        RegexOption.IGNORE_CASE
    )
    private val TORCH_ON_REGEX = Regex(
        "^(?:please\\s+)?(?:turn\\s+on|enable|switch\\s+on|start)\\s+(?:the\\s+)?(?:flashlight|torch)|^(?:flashlight|torch)\\s+(?:on|kholo|jwalo|on koro|on karo|jalao)$",
        RegexOption.IGNORE_CASE
    )
    private val TORCH_OFF_REGEX = Regex(
        "^(?:please\\s+)?(?:turn\\s+off|disable|switch\\s+off|stop)\\s+(?:the\\s+)?(?:flashlight|torch)|^(?:flashlight|torch)\\s+(?:off|bondho|bandho|off koro|band karo|bujhao)$",
        RegexOption.IGNORE_CASE
    )
    private val VOLUME_UP_REGEX = Regex("^(?:turn\\s+up|increase|raise)\\s+(?:the\\s+)?volume$|^volume\\s+up$|^awaz\\s+badhao$", RegexOption.IGNORE_CASE)
    private val VOLUME_DOWN_REGEX = Regex("^(?:turn\\s+down|decrease|lower)\\s+(?:the\\s+)?volume$|^volume\\s+down$|^awaz\\s+kam\\s+karo$", RegexOption.IGNORE_CASE)
    private val VOLUME_MUTE_REGEX = Regex("^(?:mute|silence)\\s*(?:the\\s*)?(?:volume|audio|media)?$|^volume\\s+mute$", RegexOption.IGNORE_CASE)
    private val TIMER_REGEX = Regex(
        "^(?:set\\s+(?:a\\s+)?)?timer\\s+(?:for\\s+)?(\\d+)\\s*(sec|secs|second|seconds|min|mins|minute|minutes|hr|hour|hours)(?:\\s+(?:for|named)\\s+(.+))?$",
        RegexOption.IGNORE_CASE
    )
    private val YT_SEARCH_REGEX = Regex(
        "^(?:youtube\\s+(?:par|pe|te|on)?\\s*)(.+?)\\s+(?:search\\s+(?:karo|koro)|dhoondo|chalao|play)$|^search\\s+youtube\\s+(?:for\\s+)?(.+?)$",
        RegexOption.IGNORE_CASE
    )
    private val WEB_SEARCH_REGEX = Regex(
        "^(?:google\\s+(?:par|pe)?\\s*)?search\\s+(?:for\\s+)?(.+?)$",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String): LocalNativeCommand? {
        val text = rawInput.trim().trimEnd('.', '!', '।', '?')
        if (text.isBlank()) return null
        val lower = text.lowercase()

        when {
            lower in setOf("cancel", "cancel task", "stop task", "abort task", "kaaj bondho koro", "task band karo") ->
                return LocalNativeCommand.CancelActiveTask
            lower in setOf("stop speaking", "shut up", "quiet", "chup", "be quiet", "stop talking") ->
                return LocalNativeCommand.StopVoiceOutput
            TORCH_ON_REGEX.matches(text) -> return LocalNativeCommand.SetFlashlight(true)
            TORCH_OFF_REGEX.matches(text) -> return LocalNativeCommand.SetFlashlight(false)
            VOLUME_UP_REGEX.matches(text) -> return LocalNativeCommand.AdjustVolume("UP")
            VOLUME_DOWN_REGEX.matches(text) -> return LocalNativeCommand.AdjustVolume("DOWN")
            VOLUME_MUTE_REGEX.matches(text) -> return LocalNativeCommand.AdjustVolume("MUTE")
            lower in setOf("wifi settings", "open wifi", "open wi-fi", "wifi kholo") ->
                return LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
            lower in setOf("bluetooth settings", "open bluetooth", "bluetooth kholo") ->
                return LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            lower in setOf("pause music", "play music", "pause media", "play pause", "resume music", "gaana chalao", "gaana band karo") ->
                return LocalNativeCommand.MediaControl("PLAY_PAUSE")
            lower in setOf("next song", "next track", "skip track", "agla gaana") ->
                return LocalNativeCommand.MediaControl("NEXT")
            lower in setOf("previous song", "previous track", "pichla gaana") ->
                return LocalNativeCommand.MediaControl("PREVIOUS")
            ("battery" in lower && ("storage" in lower || "status" in lower || "check" in lower || "koto" in lower || "kitni" in lower)) ||
                lower in setOf("device status", "phone status", "system status") ->
                return LocalNativeCommand.ReadDeviceStatus
            "notifications check" in lower || "check notifications" in lower || "read notifications" in lower ||
                "notification batao" in lower || "notification dekho" in lower ->
                return LocalNativeCommand.CheckNotifications
            "screen par kya" in lower || "what is on my screen" in lower || "analyze screen" in lower ||
                "screen dekho" in lower || "screen read" in lower || "screen a ki ache" in lower ->
                return LocalNativeCommand.AnalyzeScreen
            "duplicate" in lower && ("photo" in lower || "file" in lower || "dhoondo" in lower || "find" in lower || "scan" in lower) ->
                return LocalNativeCommand.FindDuplicates
        }

        TIMER_REGEX.find(text)?.let { match ->
            val value = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: return@let
            val unit = match.groupValues[2].lowercase()
            val seconds = when {
                unit.startsWith("hr") || unit.startsWith("hour") -> value * 3600
                unit.startsWith("min") -> value * 60
                else -> value
            }
            val label = match.groupValues.getOrNull(3)?.trim().orEmpty().ifBlank { "Ultron Timer" }
            return LocalNativeCommand.SetTimer(seconds, label)
        }

        YT_SEARCH_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (q.isNotBlank()) return LocalNativeCommand.SearchYouTube(q)
        }

        OPEN_APP_REGEX.find(text)?.let { match ->
            val target = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (target.isNotBlank() && target.split(" ").size <= 4) {
                return LocalNativeCommand.OpenApp(target)
            }
        }

        WEB_SEARCH_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].trim()
            if (q.isNotBlank() && q.length <= 80 && "screen" !in q.lowercase()) {
                return LocalNativeCommand.SearchWeb(q)
            }
        }
        return null
    }
}

class AppLauncherManager(private val context: Context) {

    fun getInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { resolveInfo ->
                    val pkg = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = resolveInfo.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    InstalledAppInfo(packageName = pkg, label = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun findBestMatch(query: String): InstalledAppInfo? {
        val clean = query.lowercase()
            .replace(Regex("\\b(open|launch|start|kholo|khulo|chalu|karo|kor|please|ultron|jarvis|app|the)\\b"), " ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isBlank()) return null

        val apps = getInstalledApps()
        return apps.firstOrNull { it.label.lowercase() == clean }
            ?: apps.firstOrNull { it.label.lowercase().startsWith(clean) }
            ?: apps.firstOrNull { it.label.lowercase().contains(clean) }
            ?: apps.firstOrNull { clean.contains(it.label.lowercase()) && it.label.length >= 3 }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(clean.replace(" ", "")) }
    }

    fun launchPackage(packageName: String): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchByNaturalName(nameOrCommand: String): Pair<Boolean, String> {
        val lower = nameOrCommand.lowercase()
        when {
            "settings" in lower || "setting" in lower -> {
                openSystemSettings(Settings.ACTION_SETTINGS)
                return true to "Settings"
            }
            "wifi" in lower || "wi-fi" in lower -> {
                openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
                return true to "Wi-Fi Settings"
            }
            "bluetooth" in lower -> {
                openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                return true to "Bluetooth Settings"
            }
            "display" in lower && "setting" in lower -> {
                openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS)
                return true to "Display Settings"
            }
            "camera" in lower -> {
                val opened = runCatching {
                    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) return true to "Camera"
            }
            "alarm" in lower -> {
                val opened = runCatching {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) return true to "Alarms"
            }
            "timer" in lower -> {
                val opened = runCatching {
                    val intent = Intent(AlarmClock.ACTION_SHOW_TIMERS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) return true to "Timers"
            }
            "notification" in lower && "access" in lower -> {
                openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                return true to "Notification Access"
            }
            "dialer" in lower || lower.trim() == "phone" -> {
                if (openDialer("")) return true to "Phone"
            }
        }

        val match = findBestMatch(nameOrCommand)
        if (match != null && launchPackage(match.packageName)) {
            return true to match.label
        }

        return when {
            "youtube" in lower -> {
                openUrl("https://www.youtube.com")
                true to "YouTube (Web)"
            }
            "instagram" in lower -> {
                openUrl("https://www.instagram.com")
                true to "Instagram (Web)"
            }
            "whatsapp" in lower -> {
                openUrl("https://web.whatsapp.com")
                true to "WhatsApp Web"
            }
            "facebook" in lower -> {
                openUrl("https://www.facebook.com")
                true to "Facebook (Web)"
            }
            else -> false to nameOrCommand
        }
    }

    fun openSystemSettings(action: String) {
        runCatching {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS ||
                    action == Settings.ACTION_MANAGE_WRITE_SETTINGS
                ) {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            context.startActivity(intent)
        }
    }

    fun openUrl(url: String): Boolean {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun searchWeb(query: String): Boolean {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return openUrl("https://www.google.com/search?q=$encoded")
    }

    fun searchYouTube(query: String): Boolean {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return openUrl("https://www.youtube.com/results?search_query=$encoded")
    }

    fun searchImages(query: String): Boolean {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return openUrl("https://www.google.com/search?tbm=isch&q=$encoded")
    }

    fun openDialer(phoneNumber: String = ""): Boolean {
        return runCatching {
            val uri = Uri.parse("tel:${phoneNumber.filter { it.isDigit() || it == '+' }}")
            val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openSmsDraft(recipient: String, body: String): Boolean {
        return runCatching {
            val uri = Uri.parse("smsto:${recipient.filter { it.isDigit() || it == '+' }}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun setSystemAlarm(hour: Int, minute: Int, label: String): Boolean {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun setSystemTimer(seconds: Int, label: String): Boolean {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareText(text: String, title: String = "Share from ULTRON"): Boolean {
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openEmailDraft(recipient: String, subject: String, body: String): Boolean {
        return runCatching {
            val uri = Uri.parse("mailto:${Uri.encode(recipient.trim())}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openCalendarEventDraft(title: String, startMillis: Long, durationMinutes: Int = 45): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = android.provider.CalendarContract.Events.CONTENT_URI
                putExtra(android.provider.CalendarContract.Events.TITLE, title)
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(
                    android.provider.CalendarContract.EXTRA_EVENT_END_TIME,
                    startMillis + durationMinutes * 60_000L
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAccessibilitySettings(): Boolean {
        return runCatching {
            openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            true
        }.getOrDefault(false)
    }
}
