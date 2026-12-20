package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.NotificationLogEntity
import com.example.engine.JarvisTools
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class JarvisNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == packageName || posted.isOngoing) return

        val extras = posted.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrElse { pkg.substringAfterLast('.') }

        serviceScope.launch {
            val prefs = JarvisPreferences(applicationContext).current()
            if (pkg in prefs.mutedPackages) return@launch

            val combined = "$title $text"
            val isOtp = JarvisTools.containsSensitiveOtp(combined)
            val safeMessage = if (isOtp && prefs.blockOtpAloud) {
                JarvisTools.redactSensitiveCodes(text)
            } else {
                text
            }

            val entry = NotificationLogEntity(
                packageName = pkg,
                appLabel = appLabel,
                sender = title.ifBlank { appLabel },
                message = safeMessage,
                isSensitiveOtp = isOtp,
                receivedAt = System.currentTimeMillis()
            )
            JarvisDatabase.getInstance(applicationContext).notificationLogDao().insert(entry)

            if (prefs.announceNotifications && !(isOtp && prefs.blockOtpAloud)) {
                _spokenAlerts.emit("Notification from $appLabel. ${title.take(40)}. ${safeMessage.take(80)}")
            }
        }
    }

    companion object {
        private val _spokenAlerts = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val spokenAlerts: SharedFlow<String> = _spokenAlerts.asSharedFlow()
    }
}
