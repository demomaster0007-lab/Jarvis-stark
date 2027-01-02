package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import java.net.URLEncoder
import java.util.Locale

data class AutoReplyCommand(
    val enabled: Boolean,
    val message: String?
)

data class AutoReplyResult(
    val sent: Boolean,
    val channel: String,
    val detail: String
)

object UltronAutoReplyEngine {
    const val PREFS_NAME = "ultron_auto_reply_prefs"
    const val KEY_REPLIED_SENDERS = "replied_senders"
    const val DEFAULT_BUSY_MESSAGE = "Ami ekhon busy achi, ektu por reply dichhi."

    private val SPAM_OR_SYSTEM_REGEX = Regex(
        "\\b(otp|one[- ]?time|verification|passcode|2fa|cvv|promo|offer|discount|sale|cashback|unsubscribe|noreply|no-reply|donotreply|debited|credited|alert|transaction|kyc|lottery|winner|prize)\\b",
        RegexOption.IGNORE_CASE
    )

    fun parsePayload(raw: String): Result<AutoReplyCommand> = runCatching {
        val parts = raw.split("::", limit = 2)
        val flag = parts[0].trim().uppercase(Locale.US)
        val enabled = when (flag) {
            "ON", "TRUE", "ENABLE", "ENABLED", "START" -> true
            "OFF", "FALSE", "DISABLE", "DISABLED", "STOP" -> false
            else -> throw IllegalArgumentException("Expected ON or OFF in AUTO_REPLY tag (got '$flag')")
        }
        val customMsg = parts.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        AutoReplyCommand(enabled = enabled, message = customMsg)
    }

    fun resolveChannel(packageName: String): String? {
        val pkg = packageName.lowercase(Locale.US)
        return when {
            pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b" -> "WHATSAPP"
            "messaging" in pkg || "mms" in pkg || "sms" in pkg || pkg == "com.google.android.apps.messaging" -> "SMS"
            else -> null
        }
    }

    fun normalizeSenderKey(packageName: String, sender: String): String {
        val clean = sender.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        return "${packageName.lowercase(Locale.US)}::$clean"
    }

    fun isEligibleForAutoReply(
        busyModeEnabled: Boolean,
        packageName: String,
        sender: String,
        message: String,
        isSensitiveOtp: Boolean,
        category: String,
        alreadyRepliedKeys: Set<String>
    ): Boolean {
        if (!busyModeEnabled) return false
        val channel = resolveChannel(packageName) ?: return false
        if (sender.isBlank() || message.isBlank()) return false
        if (isSensitiveOtp) return false
        if (category == "OTP_FINANCE" || category == "PROMO_SPAM") return false
        val combined = "$sender $message"
        if (JarvisTools.containsSensitiveOtp(combined)) return false
        if (JarvisTools.analyzeNotificationRisk(sender, message) != null) return false
        if (SPAM_OR_SYSTEM_REGEX.containsMatchIn(combined)) return false
        // Skip automated numeric shortcodes (e.g., 56161, VM-HDFCBK) for SMS
        if (channel == "SMS") {
            val senderLower = sender.lowercase(Locale.US)
            if (Regex("^[a-z]{2}-[a-z0-9]{4,8}$", RegexOption.IGNORE_CASE).matches(sender.trim())) return false
            if (Regex("^\\d{4,6}$").matches(sender.trim())) return false
            if ("info" in senderLower || "bank" in senderLower) return false
        }
        val key = normalizeSenderKey(packageName, sender)
        if (key in alreadyRepliedKeys) return false
        return true
    }

    fun getRepliedSenders(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_REPLIED_SENDERS, emptySet())
            .orEmpty()
            .toSet()
    }

    fun markSenderReplied(context: Context, senderKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = prefs.getStringSet(KEY_REPLIED_SENDERS, emptySet()).orEmpty().toMutableSet()
        next.add(senderKey)
        prefs.edit().putStringSet(KEY_REPLIED_SENDERS, next).apply()
    }

    fun clearRepliedSenders(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_REPLIED_SENDERS)
            .apply()
    }

    suspend fun dispatchReply(
        context: Context,
        packageName: String,
        sender: String,
        replyMessage: String
    ): AutoReplyResult {
        val channel = resolveChannel(packageName) ?: return AutoReplyResult(
            sent = false,
            channel = "NONE",
            detail = "Unsupported app package: $packageName"
        )
        val cleanReply = replyMessage.trim().ifBlank { DEFAULT_BUSY_MESSAGE }
        val senderKey = normalizeSenderKey(packageName, sender)

        return when (channel) {
            "SMS" -> {
                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                    PackageManager.PERMISSION_GRANTED
                if (!hasPerm) {
                    return AutoReplyResult(false, "SMS", "fail: SEND_SMS permission missing")
                }
                val (resolved, _) = UltronPhoneControlEngine.resolveContactPhone(context, sender)
                val phone = (resolved ?: sender).filter { it.isDigit() || it == '+' }
                if (phone.count { it.isDigit() } < 7) {
                    return AutoReplyResult(false, "SMS", "fail: No valid phone number for '$sender'")
                }
                val sentOk = runCatching {
                    val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.getSystemService(SmsManager::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        SmsManager.getDefault()
                    } ?: error("SmsManager unavailable")
                    smsManager.sendTextMessage(phone, null, cleanReply, null, null)
                    true
                }.getOrElse {
                    return AutoReplyResult(false, "SMS", "fail: ${it.localizedMessage ?: "SMS send failed"}")
                }
                if (sentOk) {
                    markSenderReplied(context, senderKey)
                    AutoReplyResult(true, "SMS", "Auto-replied via SMS to $sender")
                } else {
                    AutoReplyResult(false, "SMS", "fail: SMS dispatch failed")
                }
            }
            "WHATSAPP" -> {
                val (resolved, _) = UltronPhoneControlEngine.resolveContactPhone(context, sender)
                val digits = (resolved ?: sender).filter { it.isDigit() }
                if (digits.length < 7) {
                    return AutoReplyResult(false, "WHATSAPP", "fail: No phone number resolved for WhatsApp sender '$sender'")
                }
                val encoded = URLEncoder.encode(cleanReply, "UTF-8")
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val opened = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) {
                    markSenderReplied(context, senderKey)
                    AutoReplyResult(true, "WHATSAPP", "WhatsApp draft opened for $sender (never auto-sent)")
                } else {
                    AutoReplyResult(false, "WHATSAPP", "fail: Could not open WhatsApp wa.me draft")
                }
            }
            else -> AutoReplyResult(false, channel, "Unsupported channel")
        }
    }
}
