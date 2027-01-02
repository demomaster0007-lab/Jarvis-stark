package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.NotificationLogEntity
import com.example.engine.JarvisTools
import com.example.engine.SmartReplyPrompt
import com.example.engine.UltronAutoReplyEngine
import com.example.engine.UltronSmartReplyEngine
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
            if (JarvisTools.matchesBlockedKeywords(combined, prefs.notificationBlockedKeywords)) {
                return@launch
            }
            val isOtp = JarvisTools.containsSensitiveOtp(combined)
            val (category, priorityScore) = JarvisTools.classifyNotification(
                packageName = pkg,
                title = title,
                message = text,
                priorityKeywordsCsv = prefs.notificationPriorityKeywords
            )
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
                receivedAt = System.currentTimeMillis(),
                category = category,
                priorityScore = priorityScore
            )
            JarvisDatabase.getInstance(applicationContext).notificationLogDao().insert(entry)

            val cal = java.util.Calendar.getInstance()
            val nowMinutes = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            val quiet = JarvisTools.isWithinQuietHours(
                enabled = prefs.quietHoursEnabled,
                startHHmm = prefs.quietHoursStart,
                endHHmm = prefs.quietHoursEnd,
                nowMinutesOfDay = nowMinutes
            )
            if (prefs.announceNotifications && !quiet && !(isOtp && prefs.blockOtpAloud)) {
                _spokenAlerts.emit("Notification from $appLabel. ${title.take(40)}. ${safeMessage.take(80)}")
            }

            if (UltronAutoReplyEngine.resolveChannel(pkg) != null) {
                val suggestions = UltronSmartReplyEngine.suggestReplies(
                    sender = title.ifBlank { appLabel },
                    message = text,
                    isSensitiveOtp = isOtp,
                    category = category
                )
                if (suggestions.isNotEmpty()) {
                    _smartReplyPrompts.emit(
                        SmartReplyPrompt(
                            packageName = pkg,
                            sender = title.ifBlank { appLabel },
                            message = text.take(160),
                            suggestions = suggestions
                        )
                    )
                }
            }

            if (prefs.busyAutoReplyEnabled) {
                val repliedSenders = UltronAutoReplyEngine.getRepliedSenders(applicationContext)
                val senderLabel = title.ifBlank { appLabel }
                val eligible = UltronAutoReplyEngine.isEligibleForAutoReply(
                    busyModeEnabled = true,
                    packageName = pkg,
                    sender = senderLabel,
                    message = text,
                    isSensitiveOtp = isOtp,
                    category = category,
                    alreadyRepliedKeys = repliedSenders
                )
                if (eligible) {
                    val result = UltronAutoReplyEngine.dispatchReply(
                        context = applicationContext,
                        packageName = pkg,
                        sender = senderLabel,
                        replyMessage = prefs.busyAutoReplyMessage
                    )
                    if (result.sent) {
                        _autoReplyEvents.emit(result.detail)
                    }
                }
            }
        }
    }

    companion object {
        private val _spokenAlerts = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val spokenAlerts: SharedFlow<String> = _spokenAlerts.asSharedFlow()

        private val _autoReplyEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val autoReplyEvents: SharedFlow<String> = _autoReplyEvents.asSharedFlow()

        private val _smartReplyPrompts = MutableSharedFlow<SmartReplyPrompt>(extraBufferCapacity = 4)
        val smartReplyPrompts: SharedFlow<SmartReplyPrompt> = _smartReplyPrompts.asSharedFlow()
    }
}
