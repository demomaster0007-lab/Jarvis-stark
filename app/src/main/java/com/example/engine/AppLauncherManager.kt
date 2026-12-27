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
            .trim()
        if (clean.isBlank()) return null

        val apps = getInstalledApps()
        return apps.firstOrNull { it.label.lowercase() == clean }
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
            "notification" in lower && "access" in lower -> {
                openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                return true to "Notification Access"
            }
        }

        val match = findBestMatch(nameOrCommand)
        if (match != null && launchPackage(match.packageName)) {
            return true to match.label
        }

        // Known web fallbacks when app isn't installed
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
}
